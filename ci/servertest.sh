#!/bin/sh
# Startet einen echten Server dieser Version mit der Mod, gibt Befehle ein und sucht nach Fehlern.
# Aufruf im Projektordner: sh servertest.sh <Ergebnisordner> <Version>
aus="$1/$2.server"
mkdir -p run
echo eula=true > run/eula.txt
printf 'online-mode=false\nlevel-seed=20261226\nview-distance=4\nsimulation-distance=4\nmax-tick-time=-1\n' > run/server.properties
printf "\ntasks.named('runServer') { standardInput = System.in }\n" >> build.gradle
rm -f eingabe
mkfifo eingabe
timeout 900 sh gradlew runServer --no-daemon < eingabe > "$aus.log" 2>&1 &
pid=$!
exec 3> eingabe
i=0
while [ $i -lt 120 ] && ! grep -q 'Done (' "$aus.log" && kill -0 $pid 2>/dev/null; do sleep 5; i=$((i+1)); done
if ! grep -q 'Done (' "$aus.log"; then
  echo "fehler: Server startet nicht" > "$aus.txt"
  kill $pid 2>/dev/null
  exit 0
fi
for befehl in \
  "forceload add -48 -48 48 48" \
  "mathcraft" \
  "mathcraft season" \
  "mathcraft wind" \
  "mathcraft climate" \
  "mathcraft village" \
  "mathcraft hamlet" \
  "mathcraft ruin" \
  "mathcraft ruin tower" \
  "mathcraft war stop" \
  "summon mathcraft:guard_knight 0 120 0" \
  "summon mathcraft:guard_archer 2 120 0" \
  "summon mathcraft:guard_captain 4 120 0" \
  "loot spawn 0 120 0 loot mathcraft:chests/ruine" \
  "loot spawn 0 120 0 loot mathcraft:chests/burg" \
  "loot spawn 0 120 0 loot mathcraft:chests/schatzkammer"; do
  echo "$befehl" >&3
  sleep 4
done
sleep 10
echo stop >&3
wait $pid
ende=$?
# Fehlerzeilen, die von der Mod oder von unseren Befehlen kommen können
grep -E "Exception|/ERROR\]|/FATAL\]|Unknown or incomplete command|Incorrect argument|<--\[HERE\]|Unknown loot table|Can't find element" "$aus.log" | grep -v "No data fixer registered for" | head -40 > "$aus.fehler"
if [ $ende -eq 0 ] && grep -q "Mathcraft geladen" "$aus.log" && [ ! -s "$aus.fehler" ]; then
  echo ok > "$aus.txt"
else
  { echo "pruefen (Ende $ende)"; cat "$aus.fehler"; } > "$aus.txt"
fi
