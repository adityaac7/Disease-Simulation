# Disease Simulation — README (Jar-first)

> **JavaFX multi‑threaded agent‑based epidemic simulator**  
> Ships with a runnable **JAR** at the project root. Double‑click to launch.

---

## 1) TL;DR (Run it via JAR)

1) Make sure **Java 17+** is installed (JRE or JDK).  
2) **Double‑click** the jar in the project root (e.g., `DiseaseSimulation.jar`).  
   - If double‑click does nothing, open a terminal in the project folder and run:
     ```bash
     java -jar "DiseaseSimulation.jar"
     ```
   - On Windows: right‑click → **Open with** → **Java(TM) Platform SE binary**.  
   - On macOS: if Gatekeeper warns you, right‑click the JAR → **Open** → **Open**.

> The packaged JAR is a “fat/uber” build that includes JavaFX. If you intentionally built a thin JAR, see §9 for JavaFX module options.

---

## 2) Linux quick start (tested on Ubuntu, Fedora, Arch)

### 2.1 Check Java
```bash
java -version
```
Expected: `17.x` or newer. If missing/older, install Java:

- **Ubuntu/Debian**
  ```bash
  sudo apt update
  sudo apt install openjdk-17-jre
  ```

- **Fedora/RHEL**
  ```bash
  sudo dnf install java-17-openjdk
  ```

- **Arch/Manjaro**
  ```bash
  sudo pacman -S jre17-openjdk
  ```

> JDKs (developer kits) also work: `openjdk-17-jdk` / `java-17-openjdk-devel` / `jdk17-openjdk`.

### 2.2 Run the app
From the project root:
```bash
java -jar DiseaseSimulation.jar
```
or double‑click the JAR in your file manager:
- **GNOME Files (Nautilus):** Right‑click → **Open With Other Application…** → choose **OpenJDK Java Runtime** (or **Java**).  
- **KDE Dolphin:** Double‑click should run if file associations are set; otherwise right‑click → **Open With** → **Java**.
- **XFCE Thunar / Cinnamon Nemo:** Similar—choose **Open With** → **OpenJDK Java Runtime**.

> The executable bit is **not** required for `.jar` files. If your desktop prompts to “Display” vs “Run”, pick **Run** (or configure “Executable Text Files: Ask every time / Run”).

### 2.3 Common Linux issues
- **Double‑click opens archive manager instead of running** → Set default “Open With” to **Java Runtime** rather than Archive Manager.  
- **`java: command not found`** → Install Java 17+ (see above).  
- **HiDPI scaling on Wayland/X11** → Launch with a scaling flag if needed:  
  ```bash
  GDK_SCALE=2 java -jar DiseaseSimulation.jar
  ```
- **OpenJFX missing (only if using a thin JAR)** → Use §9 to run with `--module-path` and `--add-modules` pointing to your JavaFX SDK.

---

## 3) What this app does

Simulates disease spread in a 2D world of moving agents. Each agent is always in one state:  
**VULNERABLE → EXPOSED → SICK →** (recovers to **IMMUNE**) **or** (dies → **DEAD**).

The JavaFX GUI provides:
- a canvas rendering agents in color by state,
- controls to **Load Config**, **Run**, **Pause/Resume**, **Stop**, **Re‑run**, and **Export CSV**,
- a line chart plotting counts by state over time.

---

## 4) Repository layout (key pieces)

```
project-4-disease-simulation-f25-p4-group-16/
├─ DiseaseSimulation.jar       # runnable jar
├─ README.md
├─ src/
│  └─ DiseaseSimulation/
│     ├─ Agent.java
│     ├─ ConfigParser.java
│     ├─ Configuration.java
│     ├─ ExposureMessage.java
│     ├─ MainApp.java
│     ├─ Message.java
│     ├─ SimulationController.java
│     ├─ SimulationEngine.java
│     ├─ SimulationStatistics.java
│     └─ State.java
├─ resources/
│  ├─ vulnerable.png
│  ├─ exposed.png
│  ├─ sick.png
│  ├─ immune.png
│  └─ dead.png
├─ example_config/
│  ├─ test1.txt
│  ├─ test2.txt
│  ├─ test3.txt
│  └─ test4.txt
└─ docs/
   ├─ obj_design_disease-simulation.pdf (and .docx)
   └─ Screenshot 2025-10-27 190040.png
```

---

## 5) How to use the app

1. **Launch** the JAR (see §1 or §2).  
2. Click **Load Config** and choose a file from `example_config/` (or your own).  
3. Click **Run** to start.  
4. **Pause / Resume** to toggle, **Stop** to end, **Re‑run** to start fresh with the same config.  
5. **Speed** slider controls tick pacing.  
6. **Export CSV** writes the time‑series data (counts by state).

**State colors** (from `State.java`):
- VULNERABLE — blue
- EXPOSED — orange
- SICK — crimson
- IMMUNE — lime green
- DEAD — black

---

## 6) Configuration file format

Plain‑text, one option per line. Blank lines and `#` comments are ignored. Unknown options are skipped with a warning. The parser calls **`Configuration.validate()`** after reading all options; invalid inputs produce clear error messages.

**Supported options (spelling matters):**

| Option            | Syntax / Example                                      | Meaning |
|-------------------|--------------------------------------------------------|---------|
| `dimensions`      | `dimensions 800 600`                                   | World `width height` (positive, sensible upper bound). |
| `exposuredistance`| `exposuredistance 25`                                  | Euclidean exposure radius (≥ 0, ≤ min(width,height)). |
| `incubation`      | `incubation 5`                                         | Ticks until `EXPOSED → SICK` (≥ 0). |
| `sickness`        | `sickness 10`                                          | Ticks an agent remains `SICK` (> 0). |
| `recover`         | `recover 0.85`                                         | Probability that `SICK → IMMUNE` instead of `DEAD` (0..1). |
| `initialsick`     | `initialsick 3`                                        | Initial number of sick agents (≥ 0). |
| `initialimmune`   | `initialimmune 7`                                      | Initial number of immune agents (≥ 0). |
| `random`          | `random 100`                                           | Place **100** agents uniformly at random. |
| `grid`            | `grid 15 10`                                           | Full grid with **rows × cols** agents. |
| `randomgrid`      | `randomgrid 15 10 80`                                  | Sample **count** cells from a `rows × cols` grid. |
| `squaregrid`      | `squaregrid 142`                                       | Compact square grid with **142** agents. |
| `move`            | `move 2 80`                                            | Enable movement: `distance` (units/step), `delay` (ms between moves). |

**Validation highlights:**
- `width, height` > 0; `exposureDistance` within world size.
- `incubation ≥ 0`, `sickness > 0`, `recover ∈ [0,1]`.
- `initialsick + initialimmune ≤ agentCount`.
- For grid‑based placement: rows/cols > 0; for `randomgrid`, `count ≤ rows*cols`.
- If `move` set: `moveDistance > 0`, `moveDelay ≥ 0`.

**Examples** (see `example_config/`):
```text
# 100 agents at random, 3 initially sick
random 100
initialsick 3
exposuredistance 25
sickness 10
recover 0.9
move 2 80
```

```text
# 15 x 10 grid, with 80 random cells populated
randomgrid 15 10 80
dimensions 800 600
incubation 5
sickness 10
initialimmune 5
recover 0.8
```

```text
# Square grid with 142 agents
squaregrid 142
exposuredistance 20
incubation 5
sickness 10
recover 0.85
```

---

## 7) Internals (for contributors)

**Key classes:**
- `Configuration` — parameters and `validate()` invariants.  
  Fields include: `width, height, exposureDistance, incubationPeriod, sicknessTime, recoveryProbability, agentCount, gridRows, gridCols, initialSick, initialImmune, movementEnabled, moveDistance, moveDelay`, and enum `PlacementStrategy { GRID, SQUAREGRID, RANDOM, RANDOMGRID }`.
- `ConfigParser` — reads options (above), builds `Configuration`, then calls `validate()`.
- `Agent` — `Runnable` with a mailbox; moves, senses neighbors, triggers exposure; handles tick‑based state transitions.
- `SimulationEngine` — builds population, seeds initial states, manages the executor, tick pacing and speed multiplier; pause/resume/stop; computes `SimulationStatistics` (peak sick, totals, etc.).
- `SimulationController` — JavaFX bridge: canvas drawing, line‑chart updates, CSV export, wiring of controls.
- `MainApp` — JavaFX `Application` that constructs the scene and shows the stage.
- `Message` / `ExposureMessage` — mailbox types.
- `State` — enum mapping each state to a specific JavaFX color.

---

## 8) Data export

Exports time‑series CSV with per‑tick counts (time vs. VULNERABLE/EXPOSED/SICK/IMMUNE/DEAD). Columns may include derivatives like new infections/recoveries/deaths depending on chart wiring.

---

## 9) (Optional) Running from source instead of the JAR

> **Skip this if the JAR runs fine.** Only needed for local dev or thin‑JAR builds.

- Requires **JDK 17+** and **JavaFX 17+**.
- Compile:
  ```bash
  javac --release 17     --module-path "$JAVAFX_HOME/lib" --add-modules javafx.controls,javafx.graphics,javafx.fxml     -d out $(find src -name "*.java")
  ```
- Run:
  ```bash
  java     --module-path "$JAVAFX_HOME/lib" --add-modules javafx.controls,javafx.graphics,javafx.fxml     -cp out DiseaseSimulation.MainApp
  ```
- On Windows CMD, replace the `find` with: `dir /s /b src\*.java`.

---

## 10) Troubleshooting

- **Double‑click does nothing (any OS):** run `java -jar "DiseaseSimulation.jar"` to see console errors.  
- **“Java not found” or app won’t open:** install Java 17+.  
- **macOS Gatekeeper blocks app:** right‑click the JAR → **Open** → **Open**.  
- **Linux opens archive manager:** change default “Open With” to Java runtime (see §2.2).  
- **Hang or stutter:** lower agent count, increase `moveDelay`, or reduce speed multiplier.  
- **Validation error on config:** fix the offending line per §6; parser reports the option and line.

---

## 11) License / Credits

- Icons/colors for states are in `resources/`.
- Design notes and diagrams live in `docs/`.

*(Replace with your actual license and contributors as needed.)*
