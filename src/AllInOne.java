import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class AllInOne extends Application {

    // Флаги для отслеживания запущенных серверов
    private static AtomicBoolean calcServerRunning = new AtomicBoolean(false);
    private static AtomicBoolean progressServerRunning = new AtomicBoolean(false);
    private static AtomicBoolean gameServerRunning = new AtomicBoolean(false);

    // Флаги для отслеживания запущенных GUI
    private static AtomicBoolean calcGUIRunning = new AtomicBoolean(false);
    private static AtomicBoolean progressGUIRunning = new AtomicBoolean(false);
    private static AtomicBoolean player1Running = new AtomicBoolean(false);
    private static AtomicBoolean player2Running = new AtomicBoolean(false);

    // ======================= CALCULATOR =======================
    static class CalculatorServer {
        public static void startServer() {
            if (calcServerRunning.get()) {
                System.out.println("Calculator server already running");
                return;
            }

            new Thread(() -> {
                try (ServerSocket serverSocket = new ServerSocket(12345)) {
                    calcServerRunning.set(true);
                    System.out.println("Calculator server started on port 12345");

                    while (calcServerRunning.get()) {
                        try {
                            Socket clientSocket = serverSocket.accept();
                            new Thread(new CalculatorHandler(clientSocket)).start();
                        } catch (SocketException e) {
                            // Server socket closed
                        }
                    }
                } catch (IOException e) {
                    System.err.println("Calculator server error: " + e.getMessage());
                } finally {
                    calcServerRunning.set(false);
                }
            }).start();
        }

        public static void stopServer() {
            calcServerRunning.set(false);
        }

        static class CalculatorHandler implements Runnable {
            private Socket socket;

            public CalculatorHandler(Socket socket) {
                this.socket = socket;
            }

            @Override
            public void run() {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                     PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {

                    String expression;
                    while ((expression = in.readLine()) != null) {
                        String result = calculate(expression);
                        out.println(result);
                    }
                } catch (IOException e) {
                    // Client disconnected
                }
            }

            private String calculate(String expression) {
                try {
                    expression = expression.replaceAll("\\s+", "");
                    char operator = 0;
                    for (char op : new char[]{'+', '-', '*', '/'}) {
                        int index = expression.indexOf(op);
                        if (index > 0) {
                            operator = op;
                            break;
                        }
                    }

                    if (operator == 0) return "ERROR: Invalid format";

                    String[] parts = expression.split("\\" + operator);
                    if (parts.length != 2) return "ERROR: Invalid format";

                    double num1 = Double.parseDouble(parts[0]);
                    double num2 = Double.parseDouble(parts[1]);
                    double result;

                    switch (operator) {
                        case '+': result = num1 + num2; break;
                        case '-': result = num1 - num2; break;
                        case '*': result = num1 * num2; break;
                        case '/':
                            if (Math.abs(num2) < 1e-12) return "ERROR: Division by zero";
                            result = num1 / num2;
                            break;
                        default: return "ERROR: Unknown operator";
                    }

                    return String.format("RESULT: %.4f", result);

                } catch (NumberFormatException e) {
                    return "ERROR: Invalid number";
                }
            }
        }
    }

    // Calculator GUI
    static class CalculatorGUI {
        public static void startGUI() {
            if (calcGUIRunning.get()) {
                System.out.println("Calculator GUI already running");
                return;
            }

            Platform.runLater(() -> {
                try {
                    calcGUIRunning.set(true);
                    Stage stage = new Stage();
                    new CalculatorApp().start(stage);
                    stage.setOnCloseRequest(e -> calcGUIRunning.set(false));
                } catch (Exception e) {
                    calcGUIRunning.set(false);
                    e.printStackTrace();
                }
            });
        }

        public static class CalculatorApp extends Application {
            private TextField expressionField;
            private TextArea resultArea;

            @Override
            public void start(Stage stage) {
                stage.setTitle("Calculator");

                VBox layout = new VBox(10);
                layout.setPadding(new javafx.geometry.Insets(20));

                expressionField = new TextField();
                expressionField.setPromptText("Enter expression (e.g., 5 + 3)");

                Button calcButton = new Button("Calculate");
                resultArea = new TextArea();
                resultArea.setEditable(false);
                resultArea.setPrefHeight(150);

                calcButton.setOnAction(e -> calculate());
                expressionField.setOnAction(e -> calculate());

                layout.getChildren().addAll(
                        new Label("Calculator Client"),
                        expressionField,
                        calcButton,
                        new Label("Results:"),
                        resultArea
                );

                stage.setScene(new Scene(layout, 400, 300));
                stage.show();
            }

            private void calculate() {
                String expression = expressionField.getText().trim();
                if (expression.isEmpty()) return;

                new Thread(() -> {
                    try (Socket socket = new Socket("localhost", 12345);
                         PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                         BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {

                        out.println(expression);
                        String response = in.readLine();

                        Platform.runLater(() -> {
                            resultArea.appendText(expression + " = " + response + "\n");
                            expressionField.clear();
                        });

                    } catch (ConnectException e) {
                        Platform.runLater(() ->
                                resultArea.appendText("Error: Calculator server not running\n"));
                    } catch (IOException e) {
                        Platform.runLater(() ->
                                resultArea.appendText("Error: " + e.getMessage() + "\n"));
                    }
                }).start();
            }
        }
    }

    // ======================= PROGRESSBAR =======================
    static class ProgressServer {
        public static void startServer() {
            if (progressServerRunning.get()) {
                System.out.println("ProgressBar server already running");
                return;
            }

            new Thread(() -> {
                try (ServerSocket serverSocket = new ServerSocket(12346)) {
                    progressServerRunning.set(true);
                    System.out.println("ProgressBar server started on port 12346");

                    while (progressServerRunning.get()) {
                        try {
                            Socket clientSocket = serverSocket.accept();
                            new Thread(new ProgressHandler(clientSocket)).start();
                        } catch (SocketException e) {
                            // Server socket closed
                        }
                    }
                } catch (IOException e) {
                    System.err.println("Progress server error: " + e.getMessage());
                } finally {
                    progressServerRunning.set(false);
                }
            }).start();
        }

        public static void stopServer() {
            progressServerRunning.set(false);
        }

        static class ProgressHandler implements Runnable {
            private Socket socket;
            private volatile boolean running = true;
            private volatile boolean paused = false;

            public ProgressHandler(Socket socket) {
                this.socket = socket;
            }

            @Override
            public void run() {
                try (PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                     BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {

                    out.println("CONNECTED");

                    String command;
                    while (running && (command = in.readLine()) != null) {
                        switch (command) {
                            case "START": startProgress(out); break;
                            case "PAUSE": paused = true; break;
                            case "RESUME": paused = false; break;
                            case "STOP": running = false; break;
                        }
                    }

                } catch (IOException e) {
                    // Client disconnected
                }
            }

            private void startProgress(PrintWriter out) {
                new Thread(() -> {
                    try {
                        for (int i = 0; i <= 1000 && running; i++) {
                            while (paused && running) {
                                Thread.sleep(100);
                            }

                            if (!running) break;

                            double progress = i / 1000.0;
                            out.println("PROGRESS:" + progress);
                            Thread.sleep(20);
                        }

                        if (running) out.println("PROGRESS:1.0");

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }).start();
            }
        }
    }

    // ProgressBar GUI
    static class ProgressGUI {
        public static void startGUI() {
            if (progressGUIRunning.get()) {
                System.out.println("ProgressBar GUI already running");
                return;
            }

            Platform.runLater(() -> {
                try {
                    progressGUIRunning.set(true);
                    Stage stage = new Stage();
                    new ProgressApp().start(stage);
                    stage.setOnCloseRequest(e -> progressGUIRunning.set(false));
                } catch (Exception e) {
                    progressGUIRunning.set(false);
                    e.printStackTrace();
                }
            });
        }

        public static class ProgressApp extends Application {
            private ProgressBar progressBar;
            private Button startBtn, pauseBtn, stopBtn;
            private Socket socket;
            private PrintWriter out;
            private volatile boolean connected = false;

            @Override
            public void start(Stage stage) {
                stage.setTitle("ProgressBar Client");

                VBox layout = new VBox(10);
                layout.setPadding(new javafx.geometry.Insets(20));

                progressBar = new ProgressBar(0);
                progressBar.setPrefWidth(300);

                startBtn = new Button("Start");
                pauseBtn = new Button("Pause");
                stopBtn = new Button("Stop");

                pauseBtn.setDisable(true);
                stopBtn.setDisable(true);

                HBox buttons = new HBox(10, startBtn, pauseBtn, stopBtn);

                startBtn.setOnAction(e -> sendCommand("START"));
                pauseBtn.setOnAction(e -> {
                    if (pauseBtn.getText().equals("Pause")) {
                        sendCommand("PAUSE");
                        pauseBtn.setText("Resume");
                    } else {
                        sendCommand("RESUME");
                        pauseBtn.setText("Pause");
                    }
                });
                stopBtn.setOnAction(e -> sendCommand("STOP"));

                // Connect to server
                connectToServer();

                layout.getChildren().addAll(
                        new Label("ProgressBar Control"),
                        progressBar,
                        buttons
                );

                stage.setScene(new Scene(layout, 400, 200));
                stage.show();
            }

            private void connectToServer() {
                new Thread(() -> {
                    try {
                        socket = new Socket("localhost", 12346);
                        out = new PrintWriter(socket.getOutputStream(), true);
                        connected = true;

                        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                        // Enable buttons
                        Platform.runLater(() -> {
                            startBtn.setDisable(false);
                            pauseBtn.setDisable(false);
                            stopBtn.setDisable(false);
                        });

                        // Receive updates
                        new Thread(() -> {
                            try {
                                String message;
                                while (connected && (message = in.readLine()) != null) {
                                    if (message.startsWith("PROGRESS:")) {
                                        double progress = Double.parseDouble(message.substring(9));
                                        Platform.runLater(() -> progressBar.setProgress(progress));
                                    }
                                }
                            } catch (IOException e) {
                                if (connected) {
                                    Platform.runLater(() ->
                                            progressBar.setProgress(0));
                                }
                            }
                        }).start();

                    } catch (IOException e) {
                        Platform.runLater(() -> {
                            startBtn.setDisable(true);
                            progressBar.setProgress(0);
                        });
                    }
                }).start();
            }

            private void sendCommand(String command) {
                if (connected && out != null) {
                    out.println(command);
                }
            }
        }
    }

    // ======================= MATCHES GAME =======================
    static class GameServer {
        private static List<Player> players = new ArrayList<>();
        private static int matchesLeft = 37;
        private static int currentPlayer = 0;
        private static volatile boolean gameRunning = false;

        public static void startServer() {
            if (gameServerRunning.get()) {
                System.out.println("Game server already running");
                return;
            }

            new Thread(() -> {
                try (ServerSocket serverSocket = new ServerSocket(12347)) {
                    gameServerRunning.set(true);
                    System.out.println("Game server started on port 12347");
                    System.out.println("Waiting for 2 players...");

                    players.clear();
                    matchesLeft = 37;
                    currentPlayer = 0;
                    gameRunning = true;

                    // Accept 2 players
                    for (int i = 0; i < 2 && gameRunning; i++) {
                        Socket socket = serverSocket.accept();
                        Player player = new Player(socket, i + 1);
                        players.add(player);
                        new Thread(player).start();
                        player.send("PLAYER:" + (i + 1));
                    }

                    if (players.size() == 2) {
                        // Start game
                        broadcast("GAME_START:37");
                        nextTurn();
                    }

                } catch (IOException e) {
                    System.err.println("Game server error: " + e.getMessage());
                } finally {
                    gameServerRunning.set(false);
                    players.clear();
                }
            }).start();
        }

        public static void stopServer() {
            gameRunning = false;
            for (Player player : players) {
                player.close();
            }
            players.clear();
            gameServerRunning.set(false);
        }

        static class Player implements Runnable {
            private Socket socket;
            private PrintWriter out;
            private int playerId;
            private volatile boolean connected = true;

            public Player(Socket socket, int playerId) {
                this.socket = socket;
                this.playerId = playerId;
            }

            @Override
            public void run() {
                try {
                    out = new PrintWriter(socket.getOutputStream(), true);
                    BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                    String message;
                    while (connected && (message = in.readLine()) != null) {
                        if (message.startsWith("TAKE:")) {
                            int taken = Integer.parseInt(message.substring(5));
                            processMove(playerId, taken);
                        }
                    }

                } catch (IOException e) {
                    // Player disconnected
                } finally {
                    connected = false;
                }
            }

            public void send(String message) {
                if (out != null && connected) {
                    out.println(message);
                }
            }

            public void close() {
                connected = false;
                try {
                    if (socket != null) socket.close();
                } catch (IOException e) {}
            }
        }

        static synchronized void processMove(int playerId, int taken) {
            if (!gameRunning || playerId != currentPlayer + 1) return;
            if (taken < 1 || taken > 5 || taken > matchesLeft) return;

            matchesLeft -= taken;
            broadcast("MOVE:Player " + playerId + " took " + taken + ". Remaining: " + matchesLeft);

            if (matchesLeft == 0) {
                broadcast("WIN:Player " + playerId + " wins!");
                gameRunning = false;
                return;
            }

            nextTurn();
        }

        static void nextTurn() {
            currentPlayer = 1 - currentPlayer;
            broadcast("TURN:Player " + (currentPlayer + 1) + "'s turn");
            players.get(currentPlayer).send("YOUR_TURN");
            players.get(1 - currentPlayer).send("WAIT");
        }

        static void broadcast(String message) {
            for (Player player : players) {
                player.send(message);
            }
        }
    }

    // Game GUI
    static class GameGUI {
        public static void startGUI(int playerNumber) {
            if ((playerNumber == 1 && player1Running.get()) ||
                    (playerNumber == 2 && player2Running.get())) {
                System.out.println("Player " + playerNumber + " GUI already running");
                return;
            }

            Platform.runLater(() -> {
                try {
                    if (playerNumber == 1) player1Running.set(true);
                    else player2Running.set(true);

                    Stage stage = new Stage();
                    GameApp app = new GameApp(playerNumber);
                    app.start(stage);

                    stage.setOnCloseRequest(e -> {
                        if (playerNumber == 1) player1Running.set(false);
                        else player2Running.set(false);
                    });
                } catch (Exception e) {
                    if (playerNumber == 1) player1Running.set(false);
                    else player2Running.set(false);
                    e.printStackTrace();
                }
            });
        }

        public static class GameApp extends Application {
            private int playerId;
            private TextArea logArea;
            private Button[] takeButtons;
            private Socket socket;
            private PrintWriter out;
            private volatile boolean connected = false;

            public GameApp(int playerId) {
                this.playerId = playerId;
            }

            @Override
            public void start(Stage stage) {
                stage.setTitle("Player " + playerId + " - 37 Matches Game");

                VBox layout = new VBox(10);
                layout.setPadding(new javafx.geometry.Insets(20));

                logArea = new TextArea();
                logArea.setEditable(false);
                logArea.setPrefHeight(150);

                HBox buttons = new HBox(10);
                takeButtons = new Button[5];
                for (int i = 0; i < 5; i++) {
                    int matches = i + 1;
                    Button btn = new Button("Take " + matches);
                    btn.setOnAction(e -> takeMatches(matches));
                    btn.setDisable(true);
                    takeButtons[i] = btn;
                    buttons.getChildren().add(btn);
                }

                Label statusLabel = new Label("Player " + playerId + " - Not connected");

                layout.getChildren().addAll(
                        statusLabel,
                        logArea,
                        new Label("Take matches (1-5):"),
                        buttons
                );

                stage.setScene(new Scene(layout, 400, 300));
                stage.show();

                // Connect to server
                connectToServer(statusLabel);
            }

            private void connectToServer(Label statusLabel) {
                new Thread(() -> {
                    try {
                        socket = new Socket("localhost", 12347);
                        out = new PrintWriter(socket.getOutputStream(), true);
                        connected = true;

                        Platform.runLater(() ->
                                statusLabel.setText("Player " + playerId + " - Connected"));

                        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                        new Thread(() -> {
                            try {
                                String message;
                                while (connected && (message = in.readLine()) != null) {
                                    final String msg = message;
                                    Platform.runLater(() -> {
                                        logArea.appendText(msg + "\n");

                                        if (msg.startsWith("YOUR_TURN")) {
                                            setButtonsEnabled(true);
                                            statusLabel.setText("Player " + playerId + " - YOUR TURN!");
                                        } else if (msg.startsWith("WAIT")) {
                                            setButtonsEnabled(false);
                                            statusLabel.setText("Player " + playerId + " - Waiting...");
                                        } else if (msg.startsWith("WIN:")) {
                                            setButtonsEnabled(false);
                                            if (msg.contains("Player " + playerId)) {
                                                statusLabel.setText("Player " + playerId + " - YOU WIN!");
                                            } else {
                                                statusLabel.setText("Player " + playerId + " - You lose");
                                            }
                                        }
                                    });
                                }
                            } catch (IOException e) {
                                if (connected) {
                                    Platform.runLater(() -> {
                                        statusLabel.setText("Player " + playerId + " - Disconnected");
                                        setButtonsEnabled(false);
                                    });
                                    connected = false;
                                }
                            }
                        }).start();

                    } catch (IOException e) {
                        Platform.runLater(() -> {
                            statusLabel.setText("Player " + playerId + " - Connection failed");
                            logArea.appendText("Failed to connect: " + e.getMessage() + "\n");
                        });
                    }
                }).start();
            }

            private void takeMatches(int matches) {
                if (connected && out != null) {
                    out.println("TAKE:" + matches);
                    setButtonsEnabled(false);
                }
            }

            private void setButtonsEnabled(boolean enabled) {
                Platform.runLater(() -> {
                    for (Button btn : takeButtons) {
                        btn.setDisable(!enabled);
                    }
                });
            }
        }
    }

    // ======================= MAIN LAUNCHER GUI =======================
    @Override
    public void start(Stage primaryStage) {
        primaryStage.setTitle("All-in-One Launcher");

        VBox layout = new VBox(10);
        layout.setPadding(new javafx.geometry.Insets(20));

        // Status labels
        Label calcStatus = new Label("Calculator Server: Stopped");
        Label progressStatus = new Label("ProgressBar Server: Stopped");
        Label gameStatus = new Label("Game Server: Stopped");

        // Buttons
        Button startAllBtn = new Button("Start ALL Servers & Clients");
        Button stopAllBtn = new Button("Stop ALL Servers");

        Button startCalcBtn = new Button("Start Calculator");
        Button stopCalcBtn = new Button("Stop Calculator");

        Button startProgressBtn = new Button("Start ProgressBar");
        Button stopProgressBtn = new Button("Stop ProgressBar");

        Button startGameBtn = new Button("Start Game Server");
        Button stopGameBtn = new Button("Stop Game Server");

        Button startPlayer1Btn = new Button("Start Player 1");
        Button startPlayer2Btn = new Button("Start Player 2");

        Button exitBtn = new Button("Exit");

        // Update status periodically
        new Thread(() -> {
            while (true) {
                Platform.runLater(() -> {
                    calcStatus.setText("Calculator Server: " +
                            (calcServerRunning.get() ? "Running" : "Stopped"));
                    progressStatus.setText("ProgressBar Server: " +
                            (progressServerRunning.get() ? "Running" : "Stopped"));
                    gameStatus.setText("Game Server: " +
                            (gameServerRunning.get() ? "Running" : "Stopped"));
                });

                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }).start();

        // Button actions
        startAllBtn.setOnAction(e -> {
            CalculatorServer.startServer();
            ProgressServer.startServer();
            GameServer.startServer();

            // Wait for servers to start
            new Thread(() -> {
                try {
                    Thread.sleep(2000);
                    Platform.runLater(() -> {
                        CalculatorGUI.startGUI();
                        ProgressGUI.startGUI();
                        GameGUI.startGUI(1);
                        GameGUI.startGUI(2);
                    });
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }).start();
        });

        stopAllBtn.setOnAction(e -> {
            CalculatorServer.stopServer();
            ProgressServer.stopServer();
            GameServer.stopServer();
        });

        startCalcBtn.setOnAction(e -> {
            CalculatorServer.startServer();
            new Thread(() -> {
                try {
                    Thread.sleep(1000);
                    Platform.runLater(() -> CalculatorGUI.startGUI());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }).start();
        });

        stopCalcBtn.setOnAction(e -> CalculatorServer.stopServer());

        startProgressBtn.setOnAction(e -> {
            ProgressServer.startServer();
            new Thread(() -> {
                try {
                    Thread.sleep(1000);
                    Platform.runLater(() -> ProgressGUI.startGUI());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }).start();
        });

        stopProgressBtn.setOnAction(e -> ProgressServer.stopServer());

        startGameBtn.setOnAction(e -> GameServer.startServer());
        stopGameBtn.setOnAction(e -> GameServer.stopServer());

        startPlayer1Btn.setOnAction(e -> GameGUI.startGUI(1));
        startPlayer2Btn.setOnAction(e -> GameGUI.startGUI(2));

        exitBtn.setOnAction(e -> {
            CalculatorServer.stopServer();
            ProgressServer.stopServer();
            GameServer.stopServer();
            Platform.exit();
            System.exit(0);
        });

        // Layout organization
        VBox statusBox = new VBox(5, calcStatus, progressStatus, gameStatus);
        statusBox.setPadding(new javafx.geometry.Insets(0, 0, 10, 0));

        HBox allButtons = new HBox(10, startAllBtn, stopAllBtn);
        HBox calcButtons = new HBox(10, startCalcBtn, stopCalcBtn);
        HBox progressButtons = new HBox(10, startProgressBtn, stopProgressBtn);
        HBox gameButtons = new HBox(10, startGameBtn, stopGameBtn);
        HBox playerButtons = new HBox(10, startPlayer1Btn, startPlayer2Btn);

        layout.getChildren().addAll(
                new Label("Server Status:"),
                statusBox,
                new Separator(),
                new Label("Control:"),
                allButtons,
                new Label("Calculator:"),
                calcButtons,
                new Label("ProgressBar:"),
                progressButtons,
                new Label("Game Server:"),
                gameButtons,
                new Label("Game Players:"),
                playerButtons,
                new Separator(),
                exitBtn
        );

        primaryStage.setScene(new Scene(layout, 500, 500));
        primaryStage.show();

        // Close all servers when main window closes
        primaryStage.setOnCloseRequest(e -> {
            CalculatorServer.stopServer();
            ProgressServer.stopServer();
            GameServer.stopServer();
        });
    }

    public static void main(String[] args) {
        launch(args);
    }
}