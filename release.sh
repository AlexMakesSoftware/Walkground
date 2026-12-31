#!/usr/bin/env bash
# Builds a release from its tag on GitHub, signs it, and saves it there as a draft release to try out and publish by
# hand.
#
#   ./release.sh <version>            For example, ./release.sh 0.1.0
#   ./release.sh <version> --dry-run  Everything except creating the draft
#
# Set WALKGROUND_KEYSTORE to where the signing key is, and ANDROID_HOME to the Android SDK. apksigner asks for the
# key's password, so run this yourself, in a terminal.
set -euo pipefail

REPOSITORY=AlexMakesSoftware/Walkground
REPOSITORY_URL=https://github.com/$REPOSITORY.git
BUILD_FILE=app/build.gradle.kts
UNSIGNED_APK=app/build/outputs/apk/release/app-release-unsigned.apk
CHANGELOGS=fastlane/metadata/android/en-US/changelogs
# What git ls-remote --exit-code exits with when nothing matches.
NO_SUCH_REF=2

fail() {
    echo "$1" >&2
    exit 1
}

# The value given to a setting in the clone's build file, without any quotes.
build_setting() {
    local value
    value=$(sed -nE "s/^[[:space:]]*$1 = \"?([^\"]*)\"?[[:space:]]*$/\1/p" "$clone/$BUILD_FILE")
    [[ -n $value ]] || fail "Couldn't find $1 in $BUILD_FILE."
    echo "$value"
}

version=
dry_run=false
for argument in "$@"; do
    case $argument in
    --dry-run) dry_run=true ;;
    -*) fail "Unknown option: $argument" ;;
    *)
        [[ -z $version ]] || fail "Give only one version."
        version=$argument
        ;;
    esac
done
[[ -n $version ]] || fail "Usage: ./release.sh <version> [--dry-run], for example ./release.sh 0.1.0"
tag=v$version

[[ -n ${WALKGROUND_KEYSTORE:-} ]] || fail "Set WALKGROUND_KEYSTORE to where the signing key is."
[[ -f $WALKGROUND_KEYSTORE ]] || fail "There's no key at the path in WALKGROUND_KEYSTORE."
[[ -n ${ANDROID_HOME:-} ]] || fail "Set ANDROID_HOME to where the Android SDK is."
# Without a terminal for both, apksigner shows the password as it's typed.
[[ -t 0 && -t 1 ]] || fail "Run this in a terminal, without piping or redirecting, so the password isn't shown."
if ! $dry_run; then
    gh auth status >/dev/null 2>&1 || fail "gh isn't logged in to GitHub. Run: gh auth login"
fi

tag_status=0
git ls-remote --exit-code "$REPOSITORY_URL" "refs/tags/$tag" >/dev/null || tag_status=$?
[[ $tag_status != "$NO_SUCH_REF" ]] || fail "There's no tag $tag on GitHub. Push it first."
[[ $tag_status == 0 ]] || fail "Couldn't ask GitHub for the tag $tag."
# gh release create would add a second draft beside an existing one. The list includes drafts, and unlike asking for
# one release, it only fails if the lookup itself does.
if ! $dry_run; then
    released_tags=$(gh api --paginate "repos/$REPOSITORY/releases" --jq '.[].tag_name') ||
        fail "Couldn't ask GitHub for the existing releases."
    ! grep -qxF "$tag" <<<"$released_tags" ||
        fail "There's already a release or draft for $tag. If it's a leftover draft, delete it on GitHub."
fi

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
clone=$work/clone

git clone --quiet "$REPOSITORY_URL" "$clone"
git -C "$clone" -c advice.detachedHead=false checkout --quiet "refs/tags/$tag"

version_name=$(build_setting versionName)
[[ $version_name == "$version" ]] || fail "The app at $tag has version name $version_name, not $version."
version_code=$(build_setting versionCode)
notes=$clone/$CHANGELOGS/$version_code.txt
[[ -f $notes ]] || fail "There are no release notes at $CHANGELOGS/$version_code.txt in $tag."
build_tools=$(build_setting buildToolsVersion)
apksigner=$ANDROID_HOME/build-tools/$build_tools/apksigner
[[ -x $apksigner ]] || fail "ANDROID_HOME has no build tools $build_tools."

echo "Checking $tag"
"$clone/check.sh"
echo "Building $tag"
(cd "$clone" && ./gradlew --quiet assembleRelease)

apk_name=walkground-$version.apk
signed=$work/$apk_name
# F-Droid copies the signature onto its own build, so signing mustn't change anything else: apksigner would otherwise
# re-align the files inside, and add v1 signature files that no supported Android version reads. v4 signing is off
# because it only adds a second file, for installing over USB.
"$apksigner" sign --ks "$WALKGROUND_KEYSTORE" --alignment-preserved true \
    --v1-signing-enabled false --v4-signing-enabled false \
    --in "$clone/$UNSIGNED_APK" --out "$signed" ||
    fail "Couldn't sign with that key. Was the password right?"
"$apksigner" verify --print-certs "$signed" || fail "The signed APK didn't pass apksigner's check."

# Outside the folder that's removed on exit.
release_folder=$(mktemp -d)
mv "$signed" "$release_folder/"
signed=$release_folder/$apk_name
echo "Signed APK: $signed"

if $dry_run; then
    echo "Dry run, so no release was created."
    exit
fi

gh release create "$tag" "$signed" --repo "$REPOSITORY" --verify-tag --draft \
    --title "Walkground $version" --notes-file "$notes" ||
    fail "Creating the draft release failed. It may have left a draft behind: delete that on GitHub before trying again.
The signed APK is still at $signed"
echo "Try the draft's APK, then publish the draft on GitHub."
