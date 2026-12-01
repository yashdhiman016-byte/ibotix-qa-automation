#!/usr/bin/env bash
# Runs the whole suite and opens the Allure report (with screenshots).
# Usage: ./run-tests.sh            (visible Chrome)
#        ./run-tests.sh headless   (no browser window)
set -e
cd "$(dirname "$0")"

HEADLESS=false
[ "$1" = "headless" ] && HEADLESS=true

mvn clean test -Dheadless=$HEADLESS
mvn allure:serve
