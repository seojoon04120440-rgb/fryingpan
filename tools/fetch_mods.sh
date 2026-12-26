#!/bin/sh
# 시험용 모드 내려받기: fetch_mods.sh <fabric|forge> <폴더> <modrinth 이름>...
set -e
loader=$1; out=$2; shift 2; mkdir -p "$out"
for slug in "$@"; do
	curl -sfG "https://api.modrinth.com/v2/project/$slug/version" --data-urlencode "loaders=[\"$loader\"]" --data-urlencode 'game_versions=["1.20.1"]' -A cyber-heavy-ci > /tmp/v.json
	url=$(jq -r '.[0].files | (map(select(.primary)) + .)[0].url' /tmp/v.json)
	echo "$slug -> $(jq -r '.[0].version_number' /tmp/v.json)"
	curl -sfL "$url" -o "$out/$slug.jar"
done
