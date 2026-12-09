@echo off
rem Runs the logic checks of the clinic modules. Needs only a JDK (no database, no JavaFX).
if exist out-checks rmdir /s /q out-checks
mkdir out-checks
javac -d out-checks -sourcepath src/main/java src/test/java/nabz/check/ClinicLogicCheck.java && java -cp out-checks nabz.check.ClinicLogicCheck
