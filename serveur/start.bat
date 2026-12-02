@echo off
rem Lance le serveur Backrooms en local (Windows). Java 17 ou plus requis.
cd /d "%~dp0"
java -Xms4G -Xmx6G -jar fabric-server-launch.jar nogui
pause
