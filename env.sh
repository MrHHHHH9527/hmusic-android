# 本地音乐 Android 构建环境（仅对当前 shell 生效，不修改系统环境变量）
# 用法：source env.sh
export JAVA_HOME="/e/programefiles/jdk17"
export ANDROID_HOME="/e/programefiles/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export ANDROID_USER_HOME="/e/programefiles/android-user-home"
export GRADLE_USER_HOME="/e/programefiles/gradle-home"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
echo "JAVA_HOME=$JAVA_HOME"
echo "ANDROID_HOME=$ANDROID_HOME"
echo "GRADLE_USER_HOME=$GRADLE_USER_HOME"
