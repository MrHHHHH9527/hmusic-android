@echo off
rem LocalMusic Android build environment - current shell only, no system env changes.
set "JAVA_HOME=E:\programefiles\jdk17"
set "ANDROID_HOME=E:\programefiles\android-sdk"
set "ANDROID_SDK_ROOT=E:\programefiles\android-sdk"
set "ANDROID_USER_HOME=E:\programefiles\android-user-home"
set "GRADLE_USER_HOME=E:\programefiles\gradle-home"
set "PATH=%JAVA_HOME%\bin;%ANDROID_HOME%\platform-tools;%PATH%"
echo JAVA_HOME=%JAVA_HOME%
echo ANDROID_HOME=%ANDROID_HOME%
echo GRADLE_USER_HOME=%GRADLE_USER_HOME%
