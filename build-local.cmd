@echo off
setlocal
cd /d "%~dp0"
set "JAVA_HOME=D:\Apps\Java\jdk-17"
set "ANDROID_HOME=D:\Apps\AndroidSDK"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "ANDROID_USER_HOME=D:\Apps\AndroidSDK\user-home"
set "GRADLE_USER_HOME=D:\Apps\GradleCache"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "TEMP=%CD%\.work\tmp"
set "TMP=%TEMP%"
if not exist "%TEMP%" mkdir "%TEMP%"
if not exist ".work\home" mkdir ".work\home"
if not exist ".work\tests" mkdir ".work\tests"
set "JAVA_TOOL_OPTIONS=-Djava.io.tmpdir=%TEMP% -Duser.home=%CD%\.work\home"
javac -d ".work\tests" app/src/main/java/com/terence/accessibilitykeeper/GuardPolicy.java tests/GuardPolicyTest.java
if errorlevel 1 exit /b 1
java -cp ".work\tests" com.terence.accessibilitykeeper.GuardPolicyTest
if errorlevel 1 exit /b 1
java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --no-daemon --console=plain assembleDebug assembleRelease
exit /b %errorlevel%