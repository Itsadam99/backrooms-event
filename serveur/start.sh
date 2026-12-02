#!/usr/bin/env bash
# Lance le serveur Backrooms sur le VPS (Linux). Java 17 ou plus requis : apt install openjdk-17-jre-headless
cd "$(dirname "$0")"
exec java -Xms4G -Xmx${RAM:-8G} -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 \
  -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 \
  -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:InitiatingHeapOccupancyPercent=15 \
  -jar fabric-server-launch.jar nogui
