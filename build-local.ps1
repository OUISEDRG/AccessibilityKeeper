$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$work=Join-Path $PSScriptRoot '.work'
New-Item -ItemType Directory -Force "$work\tmp","$work\home","$work\tests" | Out-Null
$env:TEMP="$work\tmp";$env:TMP=$env:TEMP
$env:JAVA_HOME='D:\Apps\Java\jdk-17';$env:ANDROID_HOME='D:\Apps\AndroidSDK';$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME;$env:ANDROID_USER_HOME='D:\Apps\AndroidSDK\user-home';$env:GRADLE_USER_HOME='D:\Apps\GradleCache'
$env:Path="$env:JAVA_HOME\bin;"+$env:Path
$env:JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$work\tmp -Duser.home=$work\home"
& javac -d "$work\tests" app/src/main/java/com/terence/accessibilitykeeper/GuardPolicy.java tests/GuardPolicyTest.java
if($LASTEXITCODE -ne 0){throw 'Policy compilation failed'}
& java -cp "$work\tests" com.terence.accessibilitykeeper.GuardPolicyTest
if($LASTEXITCODE -ne 0){throw 'Policy tests failed'}
& java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --no-daemon --console=plain assembleDebug assembleRelease
if($LASTEXITCODE -ne 0){throw 'Build failed'}
