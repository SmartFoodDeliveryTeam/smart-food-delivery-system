@echo off
setlocal
cd /d "%~dp0"
if not exist "src\main\java" (
  echo ERROR: Extract this add-on into the original project folder, next to pom.xml.
  pause
  exit /b 1
)
if not exist "data\users.txt" (
  echo ERROR: The project's data folder is missing.
  pause
  exit /b 1
)
where javac >nul 2>&1
if errorlevel 1 (
  echo ERROR: Java JDK 17 or newer is required. Run javac -version in VS Code.
  pause
  exit /b 1
)
if not exist "gui\lib\runtime-dependencies.jar" (
  echo ERROR: gui\lib\runtime-dependencies.jar is missing. Extract the complete zip.
  pause
  exit /b 1
)
if not exist target mkdir target
if exist "target\gui-classes" rmdir /s /q "target\gui-classes"
mkdir "target\gui-classes"
javac --release 17 -encoding UTF-8 -cp "gui\lib\runtime-dependencies.jar" -sourcepath "src\main\java" -d "target\gui-classes" "gui\SmartFoodGui.java"
if errorlevel 1 (
  echo Build failed. Read the Java compiler error above.
  pause
  exit /b 1
)
java -cp "target\gui-classes;gui\lib\runtime-dependencies.jar" presentation.gui.SmartFoodGui
if errorlevel 1 pause
endlocal
