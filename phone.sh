#!/usr/bin/env bash
# Checks Walkground on a real phone, plugged in with USB debugging on.
#
#   ./phone.sh start                                Stop the phone sleeping, and turn pop-up notifications off
#   ./phone.sh install                              Build the debug app and install it over the old one
#   ./phone.sh choose [name=value ...]              Set Diagnostics choices. Any not named are as normal. If the home
#                                                   screen is showing, its wallpaper picks them up straight away
#   ./phone.sh preview                              Open a fresh preview, and wait until it's showing
#   ./phone.sh screenshots [count] [seconds apart]  Save pictures and a contact sheet (4, 2 seconds apart)
#   ./phone.sh record [seconds]                     Save a video, up to 180 seconds, and a contact sheet (10 seconds)
#   ./phone.sh finish                               Put the phone's settings and Diagnostics back. Always run this last
#
# The choices are landscape, animal, animals_ignore_walker, side_paths_often and metres_per_second. For example:
#   ./phone.sh choose landscape=MEADOW side_paths_often=true
#
# If more than one phone is plugged in, set ANDROID_SERIAL to choose one, as for adb.
set -euo pipefail
cd "$(dirname "$0")"

APP=io.github.alexmakessoftware.walkground
SERVICE=$APP/.WalkgroundService
PREVIEWER=com.android.wallpaper.livepicker
APK=app/build/outputs/apk/debug/app-debug.apk

SETTINGS=("global stay_on_while_plugged_in" "system screen_off_timeout" "global heads_up_notifications_enabled")
SAVED_SETTINGS=/data/local/tmp/walkground-saved-settings
PHONE_CAPTURES=/data/local/tmp/walkground-capture
AWAKE_MILLISECONDS=1800000

CLOSING_SECONDS=5
OPENING_SECONDS=30
# After an install, Android takes a moment to start the applied wallpaper again, or to give up on it.
WALLPAPER_RESTART_SECONDS=4
WALLPAPER_HIDING_SECONDS=2

# A preview opens on black and then plain sky, neither of which varies from left to right. A landscape does. This band
# of the picture, once scaled to 100 by 100, is above the preview's own buttons. Plain sky measured under 0.001 there,
# and a hazy wood 0.026.
LANDSCAPE_BAND=100x20+0+55
LEAST_LANDSCAPE_VARIATION=0.005
HAZE_CLEARING_SECONDS=1.5

MOST_RECORDING_SECONDS=180
RECORDING_CHECK_SECONDS=0.1
VIDEO_SHEET_PICTURES=12
SHEET_COLUMNS=4
SHEET_PICTURE_WIDTH=270

fail() {
    echo "$1" >&2
    exit 1
}

# Some of adb's errors include the phone's serial number.
adb() {
    command adb "$@" 2> >(sed -E "s/device '[^']*'/the phone/" >&2)
}

require_phone() {
    [[ $(adb get-state) == device ]] || fail "Can't reach the phone. Is it plugged in, with USB debugging allowed?"
}

require_tools() {
    local tool
    for tool in "$@"; do
        command -v "$tool" >/dev/null || fail "This needs $tool, which isn't installed."
    done
}

require_unlocked() {
    local window_state
    window_state=$(adb shell dumpsys window)
    grep -q 'isKeyguardShowing=false' <<<"$window_state" ||
        fail "The phone is locked. Ask its owner to unlock it, then try again."
}

# --- Settings ---

# Prints "none" if there's no file. If it can't be read, that mustn't look like "none", or start would save over it.
saved_settings() {
    local saved
    saved=$(adb shell "if [ -e $SAVED_SETTINGS ]; then cat $SAVED_SETTINGS; else echo none; fi") && [[ -n $saved ]] ||
        fail "Couldn't read the settings saved on the phone, so nothing was changed. Try again."
    echo "$saved"
}

start() {
    local saved
    require_unlocked
    saved=$(saved_settings)
    if [[ $saved == none ]]; then
        save_settings
    else
        echo "An earlier run wasn't finished. Keeping the settings it saved."
    fi
    adb shell svc power stayon true
    adb shell settings put system screen_off_timeout $AWAKE_MILLISECONDS
    adb shell settings put global heads_up_notifications_enabled 0
    echo "The phone will stay awake until you run: ./phone.sh finish"
}

save_settings() {
    local setting value lines=""
    for setting in "${SETTINGS[@]}"; do
        value=$(adb shell settings get $setting)
        [[ $value =~ ^(null|-?[0-9]+)$ ]] || fail "Can't read the phone's setting $setting. Nothing was changed."
        lines+="$setting $value"$'\n'
    done
    # Moved into place only once it's complete, so that a half-written file is never taken for the saved settings.
    printf '%s' "$lines" | adb shell "cat >$SAVED_SETTINGS.new &&
        [ \$(wc -l <$SAVED_SETTINGS.new) -eq ${#SETTINGS[@]} ] &&
        mv $SAVED_SETTINGS.new $SAVED_SETTINGS" ||
        fail "Couldn't save the phone's settings, so nothing was changed. Try again."
}

finish() {
    local saved
    saved=$(saved_settings)
    if [[ $saved == none ]]; then
        echo "No saved settings to put back."
    else
        restore_settings "$saved"
        adb shell rm "$SAVED_SETTINGS"
        echo "The phone's settings are back as they were."
    fi
    # Left only if the phone was unplugged during a recording.
    adb shell "rm -rf $PHONE_CAPTURES.*"
    reset_diagnostics
}

restore_settings() {
    local namespace name value
    while read -r namespace name value; do
        if [[ $value == null ]]; then
            adb shell settings delete "$namespace" "$name" </dev/null >/dev/null
        else
            adb shell settings put "$namespace" "$name" "$value" </dev/null
        fi
        [[ $(adb shell settings get "$namespace" "$name" </dev/null) == "$value" ]] ||
            fail "Couldn't put $name back to $value. Run ./phone.sh finish again."
    done <<<"$1"
}

# --- Diagnostics ---

choose() {
    local choice extras="" outcome
    for choice in "$@"; do
        [[ $choice == ?*=* ]] || fail "'$choice' should be name=value, such as landscape=MEADOW."
        extras+=$(printf ' --es %q %q' "${choice%%=*}" "${choice#*=}")
    done
    outcome=$(send_choices "$extras")
    case $outcome in
        *'result=-1, data="done"'*)
            show_wallpaper_again
            echo "Diagnostics: ${*:-everything as normal}"
            ;;
        *'data="'*)
            outcome=${outcome#*data=\"}
            fail "${outcome%\"*}"
            ;;
        *) fail "The installed Walkground can't be sent choices. Run ./phone.sh install first." ;;
    esac
}

send_choices() {
    adb shell "am broadcast --user current --include-stopped-packages -n $APP/.DiagnosticsReceiver$1"
}

# The applied wallpaper reads the choices each time it's shown. Hiding it behind another screen does that without turning
# the phone's screen off, which could lock it. If it's hidden already, it reads them when it's next shown.
show_wallpaper_again() {
    home_screen_is_showing || return 0
    adb shell am start -a android.settings.SETTINGS >/dev/null 2>&1
    sleep $WALLPAPER_HIDING_SECONDS
    adb shell input keyevent KEYCODE_HOME
}

home_screen_is_showing() {
    local home_app focus
    home_app=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN \
        -c android.intent.category.HOME | tail -n 1)
    focus=$(adb shell 'dumpsys window displays | grep "mCurrentFocus=Window"') || return 1
    [[ $home_app == */* && $focus == *" ${home_app%%/*}/"* ]]
}

# For when the app may be missing, a release build, or older than DiagnosticsReceiver.
reset_diagnostics() {
    local outcome
    outcome=$(send_choices "")
    if [[ $outcome == *'data="done"'* ]]; then
        show_wallpaper_again
        echo "Diagnostics: everything as normal"
    else
        echo "Diagnostics left alone: the installed Walkground, if any, can't be sent choices."
    fi
}

# --- Installing and previewing ---

install() {
    local wallpaper_before wallpaper_after
    ./gradlew --quiet assembleDebug
    close_previews
    # Before installing, because that restarts the applied wallpaper, which then reads them. An older version can't be
    # sent choices, so this is done again afterwards.
    send_choices "" >/dev/null
    wallpaper_before=$(applied_wallpaper)
    adb install -r "$APK"
    choose
    sleep $WALLPAPER_RESTART_SECONDS
    wallpaper_after=$(applied_wallpaper)
    [[ $wallpaper_after == "$wallpaper_before" ]] ||
        fail "Installed, but the applied wallpaper has changed. It was:
$wallpaper_before
It is now:
$wallpaper_after"
    echo "Installed. The applied wallpaper is the same as before."
}

applied_wallpaper() {
    adb shell dumpsys wallpaper | grep 'mWallpaperComponent='
}

# Android itself is connected to the applied wallpaper. Anything else that's connected is showing a preview.
preview_is_open() {
    local connections
    connections=$(adb shell dumpsys activity services "$SERVICE") || fail "Couldn't ask the phone about open previews."
    grep 'Client AppBindRecord' <<<"$connections" | grep -qv ':system/1000}'
}

# Reinstalling the app while a preview is open leaves the preview black, even if it's behind another app.
close_previews() {
    local task deadline=$((SECONDS + CLOSING_SECONDS))
    preview_is_open || return 0
    for task in $(preview_tasks); do adb shell am stack remove "$task" </dev/null; done
    while preview_is_open; do
        ((SECONDS < deadline)) ||
            fail "A preview of Walkground is open, and couldn't be closed. Close it on the phone, then try again."
        sleep 0.2
    done
}

# Leaves out a preview that another app opened as part of its own task, because closing it would close that app too.
preview_tasks() {
    adb shell dumpsys activity activities | awk -v app="$APP" -v previewer="$PREVIEWER" '
        / Hist +#[0-9]+: ActivityRecord/ {
            match($0, / t[0-9]+/)
            task = substr($0, RSTART + 2, RLENGTH - 2)
            if (index($0, " " previewer "/")) previews[task] = 1
            else if (!index($0, " " app "/")) others[task] = 1
        }
        END { for (task in previews) if (!(task in others)) print task }'
}

preview() {
    require_tools convert
    require_unlocked
    close_previews
    adb shell am start -a android.service.wallpaper.CHANGE_LIVE_WALLPAPER \
        --ecn android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT "$SERVICE" >/dev/null
    local deadline=$((SECONDS + OPENING_SECONDS))
    until landscape_is_showing; do
        ((SECONDS < deadline)) || fail "The preview didn't show a landscape within $OPENING_SECONDS seconds."
        sleep 0.2
    done
    sleep $HAZE_CLEARING_SECONDS
    [[ $(what_is_in_front) == preview ]] ||
        fail "The preview opened, but something else came in front or a notification popped up. Try again."
    echo "The preview is showing."
}

landscape_is_showing() {
    local variation
    [[ $(what_is_in_front) == preview ]] || return 1
    # The picture is only measured, never saved.
    variation=$(adb exec-out screencap -p | landscape_variation) || return 1
    awk -v variation="$variation" -v least=$LEAST_LANDSCAPE_VARIATION 'BEGIN { exit !(variation > least) }'
}

# How much the picture on standard input varies from left to right: 0 is not at all.
landscape_variation() {
    local picture_height=100
    convert png:- -colorspace Gray -scale "100x$picture_height!" -crop "$LANDSCAPE_BAND" +repage \
        -scale '100x1!' -format '%[fx:standard_deviation]' info:
}

# --- Captures ---

# Prints "preview", "settings", "notification" or "other". It's "other" if any window can be seen that isn't known to be
# harmless, such as a split screen, a chat bubble or a picture-in-picture. It's "notification" while Samsung's own kind
# of pop-up shows, which start can't turn off.
# Walkground's preview belongs to Android, and so does any other wallpaper's, but only Walkground's holds a window of
# Walkground's own.
what_is_in_front() {
    adb shell 'dumpsys window displays | grep "mCurrentFocus=Window"; dumpsys window windows' |
        awk -v app="$APP" -v previewer="$PREVIEWER" '
            function window_id() {
                match($0, /Window\{[0-9a-f]+/)
                return substr($0, RSTART, RLENGTH)
            }
            /^ *mCurrentFocus=/ { focused = window_id() }
            /^  Window #/ { window = window_id() }
            match($0, / package=[^ ]+/) { package[window] = substr($0, RSTART + 9, RLENGTH - 9) }
            /^ *mParentWindow=/ { parent[window] = window_id() }
            # Only Android itself can have windows of these types.
            / ty=(STATUS_BAR|NAVIGATION_BAR|NAVIGATION_BAR_PANEL|WALLPAPER)( |$)/ { harmless[window] = 1 }
            # The handle of the edge panel on a Samsung, at the side of the screen. The open panel fills the screen.
            /^  Window #/ { is_edge_panel = /edgepanel\.app\.CocktailBarService/ }
            /^ *mAttrs=/ && is_edge_panel && !/\(fillxfill\)/ { harmless[window] = 1 }
            /shown=true .*mDrawState=HAS_DRAWN/ { drawn[window] = 1 }
            /^  Window #.*EdgeLightingWindow/ { samsung_pop_up = window }
            /^ *isVisible=true/ { visible[window] = 1 }
            END {
                answer = "other"
                if (focused in visible && focused in drawn) {
                    if (package[focused] == app) answer = "settings"
                    if (package[focused] == previewer) {
                        for (window in visible)
                            if (parent[window] == focused && package[window] == app && window in drawn)
                                answer = "preview"
                    }
                }
                for (window in visible)
                    if (package[window] != app && package[window] != previewer && !(window in harmless))
                        answer = "other"
                if (samsung_pop_up in visible) answer = "notification"
                print answer
            }'
}

# Takes what to say has happened to the capture if not.
require_only_walkground_showing() {
    case $(what_is_in_front) in
        preview | settings) ;;
        notification) fail "$1 A notification popped up. Try again." ;;
        *) fail "$1 Only Walkground's own preview or settings page may be showing. Close any other app, chat bubble or \
floating window, run ./phone.sh preview, then try again." ;;
    esac
}

folder=""
phone_folder=""
finished_capture=false

delete_unfinished_capture() {
    if [[ -n $phone_folder ]]; then
        # Lets the recording end before its file goes, if it's still running.
        adb shell "if [ -e $phone_folder/pid ]; then
                pid=\$(cat $phone_folder/pid)
                kill -INT \$pid 2>/dev/null
                while kill -0 \$pid 2>/dev/null; do sleep 0.1; done
            fi
            rm -rf $phone_folder" ||
            echo "Couldn't delete the recording from the phone. Plug it in and run ./phone.sh finish." >&2
    fi
    if [[ -n $folder && $finished_capture == false ]]; then rm -rf "$folder"; fi
}

begin_capture() {
    require_only_walkground_showing "Nothing was captured."
    trap delete_unfinished_capture EXIT
    trap 'exit 1' INT TERM HUP
    folder=$(mktemp -d "${TMPDIR:-/tmp}/walkground-XXXXXX")
}

end_capture() {
    finished_capture=true
    echo "Saved in $folder"
}

screenshots() {
    local count=${1:-4} seconds_apart=${2:-2} number
    [[ $count =~ ^[1-9][0-9]*$ ]] || fail "The count must be a whole number above 0."
    [[ $seconds_apart =~ ^[0-9]+(\.[0-9]+)?$ ]] || fail "The seconds apart must be a number."
    require_tools montage
    begin_capture
    for ((number = 1; number <= count; number++)); do
        ((number == 1)) || sleep "$seconds_apart"
        require_only_walkground_showing "The pictures have been deleted."
        adb exec-out screencap -p >"$folder/$(printf '%03d' "$number").png"
        require_only_walkground_showing "The pictures have been deleted."
    done
    montage "$folder"/*.png -tile "${SHEET_COLUMNS}x" -geometry "${SHEET_PICTURE_WIDTH}x+4+4" "$folder/contact-sheet.png"
    end_capture
}

record() {
    local seconds=${1:-10} recorder video length
    [[ $seconds =~ ^[1-9][0-9]*$ ]] && ((seconds <= MOST_RECORDING_SECONDS)) ||
        fail "The seconds must be a whole number from 1 to $MOST_RECORDING_SECONDS."
    require_tools ffmpeg ffprobe
    begin_capture
    video=$folder/video.mp4
    phone_folder=$(adb shell mktemp -d "$PHONE_CAPTURES.XXXXXX")
    require_only_walkground_showing "Nothing was captured."
    adb shell "echo \$\$ >$phone_folder/pid; exec screenrecord --time-limit $seconds $phone_folder/video.mp4" </dev/null &
    recorder=$!
    while kill -0 $recorder 2>/dev/null; do
        require_only_walkground_showing "The recording has been deleted."
        sleep $RECORDING_CHECK_SECONDS
    done
    wait $recorder || fail "The recording failed."
    require_only_walkground_showing "The recording has been deleted."
    adb pull "$phone_folder/video.mp4" "$video" >/dev/null
    length=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$video")
    ffmpeg -v error -i "$video" -frames:v 1 -vf \
        "fps=$VIDEO_SHEET_PICTURES/$length,scale=$SHEET_PICTURE_WIDTH:-1,tile=${SHEET_COLUMNS}x$((VIDEO_SHEET_PICTURES / SHEET_COLUMNS))" \
        "$folder/contact-sheet.png"
    end_capture
}

command=${1:-}
case $command in
    start | install | choose | preview | screenshots | record | finish)
        shift
        require_tools adb
        require_phone
        "$command" "$@"
        ;;
    *)
        sed -n '2,/^set /{/^set /d;s/^# \{0,1\}//p}' "$0" >&2
        exit 1
        ;;
esac
