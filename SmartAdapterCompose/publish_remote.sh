#!/bin/bash

set -e

if [[ `git status --porcelain` ]]; then
  echo "Commit the changes before publishing."
else
  ./gradlew publish
  ./gradlew -p smartadapter-compose-gradle-plugin publish
fi
