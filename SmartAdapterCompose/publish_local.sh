#!/bin/bash

set -e

# Build and install the artifacts locally to mavenLocal.
./gradlew -PRELEASE_SIGNING_ENABLED=false publishToMavenLocal
./gradlew -p smartadapter-compose-gradle-plugin -PRELEASE_SIGNING_ENABLED=false publishToMavenLocal
