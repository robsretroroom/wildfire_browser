#!/bin/bash
# wait-for-build.sh <run id> <folder>: waits for a run on GitHub, puts the logs of its jobs into the folder, and shows errors, failed tests and changed pictures
R=repos/robsretroroom/wildfire_browser; mkdir -p "$2"
for i in $(seq 1 57); do s=$(gh api $R/actions/runs/$1 --jq '.status+" "+(.conclusion//"")'); case "$s" in completed*) break;; esac; sleep 10; done
echo "$s"; case "$s" in completed*) ;; *) exit;; esac
sleep 10; gh api $R/actions/runs/$1/jobs --jq '.jobs[]|"\(.id) \(.name) \(.conclusion)"' | tee $2/jobs
while read id name rest; do gh api $R/actions/jobs/$id/logs > $2/$name.log; echo "-- $name"; grep -avE 'FIREPIC|FIREDIFF' $2/$name.log | grep -aE 'e: |FAILED|What went wrong|FIRECHANGE|BUILD (SUCC|FAIL)|<failure|submodule path|Tests: [0-9]+ ran' | cut -c30-260 | sort -u | head -90; done < $2/jobs
