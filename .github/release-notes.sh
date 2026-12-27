#!/bin/sh
# The CHANGELOG.md section of the release tagged $1 (v0.2.0), on stdout. Fails if the tag isn't gradle.properties'
# mod_version, or the changelog says nothing about it.
set -eu
version=${1#v}
built=$(sed -n 's/^mod_version=//p' gradle.properties)
if [ "$1" != "v$built" ]; then
    echo "Tag $1, but gradle.properties builds $built" >&2
    exit 1
fi
notes=$(awk -v head="## $version" '/^## / { on = ($0 == head); next } on' CHANGELOG.md | sed '/./,$!d')
if [ -z "$notes" ]; then
    echo "CHANGELOG.md has no '## $version' section" >&2
    exit 1
fi
printf '%s\n' "$notes"
