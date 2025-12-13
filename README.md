# Disease Simulation Project

A JavaFX-based multi-threaded epidemic simulator that models disease spread through a population of moving agents. Just double-click the JAR file to run it!

---

## Quick Start

Make sure you have **Java 17 or newer** installed, then double-click `DiseaseSimulation.jar` in the project root.

If double-clicking doesn't work:
- **Windows**: Right-click the JAR → Open with → Java(TM) Platform SE binary
- **macOS**: Right-click → Open → Open (if Gatekeeper blocks it)
- **Linux**: Run `java -jar DiseaseSimulation.jar` from terminal, or set your file manager to open JARs with Java

You can also run it from the command line:
     ```bash
java -jar DiseaseSimulation.jar
```

---

## What This Does

This simulator shows how a disease spreads through a population. Agents move around a 2D world and can be in different states:
- **VULNERABLE** (blue) - healthy, can get infected
- **EXPOSED** (orange) - infected but not showing symptoms yet
- **SICK** (red) - showing symptoms and can spread the disease
- **IMMUNE** (green) - recovered and can't get infected again
- **DEAD** (black) - died from the disease

The simulation runs in real-time with a visual canvas showing all the agents, plus charts and statistics tracking what's happening.

---

## Features We Implemented

### Core Requirements
- Multi-threaded agent-based simulation with configurable population
- Agent movement with customizable speed and delay
- Disease state transitions (Vulnerable → Exposed → Sick → Immune/Dead)
- Configurable parameters: exposure distance, incubation period, sickness duration, recovery probability
- Multiple agent placement strategies (random, grid, square grid, random grid)
- Configuration file parser with validation
- JavaFX GUI with canvas rendering
- Pause, resume, stop, and re-run controls
- Speed multiplier slider

### Additional Features

**1. Real-time Statistics Panel**
- Shows current population counts for each state
- Tracks total infections, deaths, and recoveries
- Displays infection rate, case fatality rate, and recovery rate as percentages
- Shows peak sick count and when it occurred
- Updates automatically during the simulation

**2. Time-Series Plots**
- Live line chart showing how the population in each state changes over time
- Five colored lines (one for each state) that update as the simulation runs
- Chart automatically manages memory by trimming old data points
- Can see the disease spread pattern visually over time

**3. Event Log**
- Text area that logs important events as they happen
- Logs when agents get exposed, become sick, recover, or die
- Logs simulation lifecycle events (start, stop, pause, resume)
- Helps track what's happening in the simulation in real-time

**4. Immunity System**
- Agents that recover from sickness become immune
- Immune agents cannot be infected again (they stay in IMMUNE state)
- You can set initial immune agents in the config file
- Immunity is permanent for the duration of the simulation

**5. CSV Export**
- Export all the time-series data to a CSV file
- Includes timestamps and counts for each state
- Useful for analyzing the simulation data later

**6. Agent Details on Click**
- Click any agent on the canvas to see detailed information about it
- Shows the agent's ID, current state, position, and other stats

---

## How to Use

1. Launch the app (double-click the JAR or run from terminal)
2. Click **Load Config** and pick a config file (there are examples in `example_config/`)
3. Click **Run** to start the simulation
4. Watch the agents move around and the disease spread
5. Use **Pause/Resume** to pause the simulation, **Stop** to end it, or **Re-run** to start over with the same config
6. Adjust the **Speed** slider to make it run faster or slower
7. Check the **Statistics** panel on the right to see real-time metrics
8. Watch the **Event Log** to see what's happening
9. Click **Export CSV** to save the data when the simulation is stopped

---

## Configuration Files

Config files are plain text, one option per line. You can use `#` for comments and blank lines are ignored.

Here are the options you can set:

| Option | Example | What it does |
|--------|---------|--------------|
| `dimensions` | `dimensions 800 600` | Sets the world size (width and height) |
| `exposuredistance` | `exposuredistance 25` | How close agents need to be to spread disease |
| `incubation` | `incubation 5` | How many ticks before EXPOSED becomes SICK |
| `sickness` | `sickness 10` | How long an agent stays SICK |
| `recover` | `recover 0.85` | Probability of recovery (0.0 to 1.0) |
| `initialsick` | `initialsick 3` | How many agents start sick |
| `initialimmune` | `initialimmune 7` | How many agents start immune |
| `random` | `random 100` | Place 100 agents randomly |
| `grid` | `grid 15 10` | Full grid with 15 rows and 10 columns |
| `randomgrid` | `randomgrid 15 10 80` | Random 80 cells from a 15x10 grid |
| `squaregrid` | `squaregrid 142` | Compact square grid with 142 agents |
| `move` | `move 2 80` | Enable movement: distance 2, delay 80ms |

**Example config file:**
```text
# 100 random agents, 3 start sick
random 100
initialsick 3
exposuredistance 25
incubation 5
sickness 10
recover 0.9
move 2 80
```

The parser will validate everything and give you clear error messages if something's wrong.

---

## Project Structure

```text
project-4-disease-simulation-f25-p4-group-16/
├─ DiseaseSimulation.jar       # The runnable JAR file
├─ README.md                   # This file
├─ src/
│  └─ DiseaseSimulation/
│     ├─ Agent.java            # Individual agent logic and state management
│     ├─ ConfigParser.java     # Reads and parses config files
│     ├─ Configuration.java    # Holds all simulation parameters
│     ├─ ExposureMessage.java # Message type for agent communication
│     ├─ MainApp.java          # JavaFX application entry point
│     ├─ Message.java          # Base message class
│     ├─ SimulationController.java # Handles UI and coordinates everything
│     ├─ SimulationEngine.java    # Core simulation logic
│     ├─ SimulationStatistics.java # Statistics calculations
│     └─ State.java            # Agent state enum
├─ resources/                  # Agent icons for each state
│  ├─ vulnerable.png
│  ├─ exposed.png
│  ├─ sick.png
│  ├─ immune.png
│  └─ dead.png
├─ example_config/             # Example configuration files
│  ├─ test1.txt
│  ├─ test2.txt
│  ├─ test3.txt
│  └─ test4.txt
└─ docs/                       # Design documents
   └─ obj_design_disease-simulation.pdf
```

---

## Technical Details

The simulation uses a multi-threaded architecture where each agent runs in its own thread. Agents communicate through message passing, and the engine coordinates everything using thread-safe collections and atomic variables.

Key classes:
- `SimulationEngine` - Creates agents, manages the thread pool, tracks statistics
- `Agent` - Each agent is a Runnable that moves, checks for nearby sick agents, and transitions between states
- `SimulationController` - Handles all the JavaFX UI updates, drawing, chart updates, and user interactions
- `Configuration` - Stores all the parameters and validates them
- `SimulationStatistics` - Calculates and provides statistics snapshots

The GUI updates the canvas, chart, and statistics panel at different rates to keep things smooth. The chart updates about 4 times per second, and statistics update about 2 times per second.

---

## Building from Source (Optional)

If you want to compile it yourself, you'll need:
- JDK 17 or newer
- JavaFX 17 or newer

Set `JAVAFX_HOME` to your JavaFX installation, then:

**Compile:**
```bash
javac --release 17 --module-path "$JAVAFX_HOME/lib" --add-modules javafx.controls,javafx.graphics,javafx.fxml -d out $(find src -name "*.java")
```

**Run:**
```bash
java --module-path "$JAVAFX_HOME/lib" --add-modules javafx.controls,javafx.graphics,javafx.fxml -cp out DiseaseSimulation.MainApp
```

On Windows, replace `$(find src -name "*.java")` with `dir /s /b src\*.java`.

---

## Troubleshooting

- **JAR won't open**: Make sure Java 17+ is installed. Run `java -version` to check.
- **App is slow or stuttering**: Try reducing the number of agents, increasing the move delay, or lowering the speed multiplier.
- **Config file errors**: The parser will tell you which line has the problem. Check the format in section above.
- **Linux opens JAR in archive manager**: Change the default "Open With" action to Java Runtime instead of Archive Manager.

---

## Contributions

This project was built by our team for a course assignment. Here's who worked on what:

**Sushant Bogati**
- Built the JavaFX GUI application (MainApp) that sets up the canvas, controls, charts, and panels
- Implemented the SimulationController class with all UI interactions, drawing, and event handling
- Created the SimulationStatistics class and integrated real-time statistics updates
- Developed the time-series chart visualization and CSV export functionality
- Added the event logging system that tracks agent state changes
- Implemented agent icon loading and rendering from the resources folder
- Fixed bugs related to run/rerun button functionality and agent initialization
- Added configuration validation methods
- Worked on the Agent class run method and SimulationEngine comments

**Aditya Chauhan**
- Implemented the core Agent class with movement, state transitions, and disease spread mechanics
- Created the ConfigParser class that reads and parses configuration files
- Developed the Configuration class and its validation logic
- Built the ExposureMessage and Message classes for agent communication
- Set up the multi-threading architecture and agent execution
- Cleaned up code, removed warnings, and added comprehensive Javadoc comments
- Created the object design documentation
- Built and packaged the final JAR file

---

## Credits

- Agent state icons are in the `resources/` folder
- Design documents and diagrams are in `docs/`
- Built with JavaFX for the GUI
