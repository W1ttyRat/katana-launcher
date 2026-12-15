# 014 Migrate to Gradle

Status: open
Depends on: none

## Goal
Replace build.ps1 with a Gradle Android project when the source files outgrow the manual build, or when tests are needed.

## Done when
- ./gradlew assembleDebug produces the same APK; build.ps1 removed.
