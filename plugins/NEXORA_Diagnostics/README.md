# NEXORA_Diagnostics 1.0.0

Lightweight diagnostics for Nukkit-MOT / MCPEHost.

1. Copy `NEXORA_Diagnostics.jar` into `plugins/`.
2. Restart the server and allow 5-10 minutes of normal play, including a period when freezes occur.
3. Run `/nexoradiag` as an operator.
4. Download and send both files from `plugins/NEXORA_Diagnostics/`:
   - `ticks.csv` — one sample per second, including tick interval, average/maximum tick duration, count of ticks >=100 ms, online count, heap and GC counters.
   - newest `report-*.txt` — Java/OS/heap/GC information and a JVM thread dump.

The plugin does not upload data or open network connections. It only writes local files.
