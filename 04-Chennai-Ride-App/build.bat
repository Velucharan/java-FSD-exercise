@echo off
chcp 65001 >nul
setlocal
if exist out rmdir /s /q out
mkdir out
javac --release 17 -encoding UTF-8 -d out ^
  src\com\ridehailing\exception\*.java ^
  src\com\ridehailing\time\*.java ^
  src\com\ridehailing\model\common\*.java ^
  src\com\ridehailing\model\vehicle\*.java ^
  src\com\ridehailing\model\user\*.java ^
  src\com\ridehailing\model\payment\*.java ^
  src\com\ridehailing\notification\*.java ^
  src\com\ridehailing\model\ride\*.java ^
  src\com\ridehailing\service\*.java ^
  src\com\ridehailing\app\*.java ^
  src\com\ridehailing\check\*.java
if errorlevel 1 exit /b 1

echo === Running SelfCheck ===
java -Dfile.encoding=UTF-8 -cp out com.ridehailing.check.SelfCheck
if errorlevel 1 exit /b 1

echo.
echo === Running ChennaiRideApp ===
java -Dfile.encoding=UTF-8 -cp out com.ridehailing.app.ChennaiRideApp
