#!/usr/bin/env bash
# Tests should set their own scenes. One that generates a world from a seed, or takes its random numbers from one, hides
# what it's testing, can miss the awkward case, and breaks when world generation changes. This fails if a test or test
# helper uses a seed and isn't on the list below, or is on the list and doesn't need to be.
set -euo pipefail
cd "$(dirname "$0")"

SEED_WORDS='GeneratedWorld|SeededRandom|Random|randomiserFor|stripSeed|BiomeRoute'

APP=app/src/test/kotlin/io/github/alexmakessoftware/walkground
WORLD=world/src/test/kotlin/io/github/alexmakessoftware/walkground/world

# The files that may use a seed, each with why.
declare -A ALLOWED=(
    [$WORLD/OnlyAnimalTest.kt]="tests the generated world's only animal"
    [$WORLD/DrawnGroundHeightTest.kt]="tests generated ground"
    [$WORLD/WorldTest.kt]="tests generated landscapes and their random numbers"
    [$WORLD/NoiseTest.kt]="tests random numbers"
    [$WORLD/SeededRandomTest.kt]="tests random numbers"
    [$WORLD/BiomeRouteTest.kt]="tests generated routes"
    [$APP/world/FarSceneryTest.kt]="tests the far scenery of generated landscapes"
    [$APP/world/StripShapeTest.kt]="tests the strips of generated landscapes"
    [$APP/world/MeshTest.kt]="tests rough shapes"
    [$APP/StripBuilderTest.kt]="needs strips that differ from each other and between levels of detail"
)

failed=0
fail() {
    echo "$1" >&2
    failed=1
}

while IFS= read -r file; do
    if [[ ! -v ALLOWED[$file] ]]; then
        fail "$file uses a seed. A test should set its own scene, with ScriptedWorld and FixedRandomiser, so that a reader
can see what it tests and changing world generation can't break it. If it really needs one, add it to the list in
check-test-seeds.sh, with why."
    fi
done < <(grep -rlwE "$SEED_WORDS" --include='*.kt' world/src/test* app/src/test*)

for file in "${!ALLOWED[@]}"; do
    if [[ ! -f $file ]]; then
        fail "$file is allowed a seed in check-test-seeds.sh, but no longer exists. Take it off the list."
    elif ! grep -qwE "$SEED_WORDS" "$file"; then
        fail "$file is allowed a seed in check-test-seeds.sh, but no longer uses one. Take it off the list."
    fi
done

exit "$failed"
