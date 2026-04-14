# Evil-Residents-OS
Operating System Project which requires building a simulated operating system that interprets programs as processes and manages them through memory allocation, scheduling, system calls, and synchronization using mutexes.

## Run

**Prereqs**
- JDK 21
- Maven (`mvn` on PATH)

**One command (Windows)**
- PowerShell: `./run.ps1`
- CMD: `run.bat`

**VS Code task**
- Run Task → `Run OS Simulation`

**Manual**
- `mvn -f "os project/pom.xml" javafx:run`

## GUI Controls
- **Instr / Tick**: how many instructions execute per clock tick.
- **Program Arrivals**: set arrival times (P1/P2/P3) before starting the simulation.
