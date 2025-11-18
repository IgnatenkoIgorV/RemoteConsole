package IgnatenkoIgor.client;

import IgnatenkoIgor.protocol.ProtocolConstants;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.*;
import java.net.InetAddress;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RemoteConsoleClient extends JFrame {
    // Сетевые компоненты
    private Socket socket;
    private PrintWriter output;
    private BufferedReader input;
    private volatile boolean connected = false;
    private ExecutorService messageReceiver;

    // GUI компоненты
    private JTextArea outputArea;
    private JTextField inputField;
    private JTextField hostField;
    private JTextField portField;
    private JTextField userField;
    private JPasswordField passField;
    private JButton connectButton;
    private JButton authButton;
    private JButton disconnectButton;
    private JPanel authPanel;
    private JPanel consolePanel;
    private JLabel statusLabel;
    private JTextArea welcomeArea;

    // Цвета статуса
    private final Color COLOR_DISCONNECTED = new Color(220, 220, 220);
    private final Color COLOR_CONNECTED = new Color(173, 216, 230);
    private final Color COLOR_AUTHENTICATED = new Color(144, 238, 144);
    private final Color COLOR_ERROR = new Color(255, 182, 193);

    public RemoteConsoleClient() {
        messageReceiver = Executors.newSingleThreadExecutor();
        initializeGUI();
    }

    private void initializeGUI() {
        setTitle("Удалённая консоль Windows");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 700);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        createStatusBar();
        createAuthPanel();
        createConsolePanel();

        showAuthPanel();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                disconnect();
            }
        });
    }

    private void createStatusBar() {
        statusLabel = new JLabel(" Не подключено ");
        statusLabel.setOpaque(true);
        statusLabel.setBackground(COLOR_DISCONNECTED);
        statusLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLoweredBevelBorder(),
                BorderFactory.createEmptyBorder(3, 10, 3, 10)
        ));
        statusLabel.setFont(new Font("Arial", Font.BOLD, 12));
    }

    private void createAuthPanel() {
        authPanel = new JPanel(new BorderLayout());
        authPanel.setBorder(BorderFactory.createEmptyBorder(50, 50, 50, 50));
        authPanel.setBackground(new Color(240, 240, 240));

        JLabel titleLabel = new JLabel("Удалённая консоль Windows", JLabel.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 24));
        titleLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 30, 0));
        authPanel.add(titleLabel, BorderLayout.NORTH);

        JPanel formPanel = createFormPanel();
        authPanel.add(formPanel, BorderLayout.CENTER);

        welcomeArea = new JTextArea();
        welcomeArea.setText(
                "Добро пожаловать в удалённую консоль Windows!\n\n" +
                        "Возможности:\n" +
                        "• Удалённое выполнение команд CMD\n" +
                        "• Простая аутентификация\n" +
                        "• Вывод в реальном времени\n\n" +
                        "Для начала работы заполните форму подключения."
        );
        welcomeArea.setEditable(false);
        welcomeArea.setBackground(new Color(250, 250, 250));
        welcomeArea.setFont(new Font("Arial", Font.PLAIN, 12));
        welcomeArea.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JScrollPane welcomeScroll = new JScrollPane(welcomeArea);
        welcomeScroll.setPreferredSize(new Dimension(400, 150));
        welcomeScroll.setBorder(BorderFactory.createTitledBorder("Информация"));

        authPanel.add(welcomeScroll, BorderLayout.SOUTH);
    }

    private JPanel createFormPanel() {
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(Color.WHITE);
        formPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("Подключение к серверу"),
                BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel hostLabel = new JLabel("Сервер:");
        hostLabel.setFont(new Font("Arial", Font.BOLD, 12));
        hostField = new JTextField("localhost", 20);
        hostField.setFont(new Font("Arial", Font.PLAIN, 12));

        JLabel portLabel = new JLabel("Порт:");
        portLabel.setFont(new Font("Arial", Font.BOLD, 12));
        portField = new JTextField("8888", 20);
        portField.setFont(new Font("Arial", Font.PLAIN, 12));

        JLabel userLabel = new JLabel("Имя пользователя:");
        userLabel.setFont(new Font("Arial", Font.BOLD, 12));
        userField = new JTextField("Name", 20);
        userField.setFont(new Font("Arial", Font.PLAIN, 12));

        JLabel passLabel = new JLabel("Пароль:");
        passLabel.setFont(new Font("Arial", Font.BOLD, 12));
        passField = new JPasswordField("123", 20);
        passField.setFont(new Font("Arial", Font.PLAIN, 12));

        connectButton = createStyledButton("Подключиться", new Color(0, 120, 215));
        connectButton.addActionListener(e -> connectToServer());

        authButton = createStyledButton("Войти", new Color(0, 153, 0));
        authButton.setEnabled(false);
        authButton.addActionListener(e -> authenticate());

        disconnectButton = createStyledButton("Отключиться", Color.RED);
        disconnectButton.setEnabled(false);
        disconnectButton.addActionListener(e -> disconnect());

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 1;
        formPanel.add(hostLabel, gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        formPanel.add(hostField, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 1;
        formPanel.add(portLabel, gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        formPanel.add(portField, gbc);

        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 1;
        formPanel.add(userLabel, gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        formPanel.add(userField, gbc);

        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 1;
        formPanel.add(passLabel, gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        formPanel.add(passField, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        buttonPanel.setBackground(Color.WHITE);
        buttonPanel.add(connectButton);
        buttonPanel.add(authButton);
        buttonPanel.add(disconnectButton);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 3;
        gbc.insets = new Insets(20, 0, 0, 0);
        formPanel.add(buttonPanel, gbc);

        return formPanel;
    }

    private JButton createStyledButton(String text, Color color) {
        JButton button = new JButton(text);
        button.setBackground(color);
        button.setForeground(Color.WHITE);
        button.setFont(new Font("Arial", Font.BOLD, 12));
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createRaisedBevelBorder(),
                BorderFactory.createEmptyBorder(8, 15, 8, 15)
        ));

        button.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                button.setBackground(color.darker());
            }
            public void mouseExited(MouseEvent e) {
                button.setBackground(color);
            }
        });

        return button;
    }

    private void createConsolePanel() {
        consolePanel = new JPanel(new BorderLayout());
        consolePanel.setBackground(Color.WHITE);

        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controlPanel.setBackground(Color.WHITE);
        controlPanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        JButton clearButton = createStyledButton("Очистить", Color.GRAY);
        clearButton.addActionListener(e -> outputArea.setText(""));

        disconnectButton.addActionListener(e -> disconnect());

        controlPanel.add(clearButton);
        controlPanel.add(disconnectButton);

        outputArea = new JTextArea();
        outputArea.setEditable(false);
        outputArea.setBackground(Color.BLACK);
        outputArea.setForeground(Color.WHITE);
        outputArea.setFont(new Font("Consolas", Font.PLAIN, 13));
        outputArea.setCaretColor(Color.WHITE);

        JScrollPane outputScroll = new JScrollPane(outputArea);
        outputScroll.setBorder(BorderFactory.createTitledBorder("Вывод консоли"));

        JPanel inputPanel = new JPanel(new BorderLayout());
        inputPanel.setBackground(Color.WHITE);
        inputPanel.setBorder(BorderFactory.createTitledBorder("Ввод команд"));

        inputField = new JTextField();
        inputField.setEnabled(false);
        inputField.setFont(new Font("Consolas", Font.PLAIN, 12));
        inputField.addActionListener(e -> sendCommand());

        JButton sendButton = createStyledButton("Отправить", new Color(0, 120, 215));
        sendButton.setEnabled(false);
        sendButton.addActionListener(e -> sendCommand());

        inputField.putClientProperty("sendButton", sendButton);

        inputPanel.add(new JLabel(" Команда: "), BorderLayout.WEST);
        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        consolePanel.add(controlPanel, BorderLayout.NORTH);
        consolePanel.add(outputScroll, BorderLayout.CENTER);
        consolePanel.add(inputPanel, BorderLayout.SOUTH);
    }

    private void showAuthPanel() {
        SwingUtilities.invokeLater(() -> {
            getContentPane().removeAll();
            add(statusLabel, BorderLayout.NORTH);
            add(authPanel, BorderLayout.CENTER);
            revalidate();
            repaint();
            updateStatus("Не подключено", COLOR_DISCONNECTED);
        });
    }

    private void showConsolePanel() {
        SwingUtilities.invokeLater(() -> {
            getContentPane().removeAll();
            add(statusLabel, BorderLayout.NORTH);
            add(consolePanel, BorderLayout.CENTER);
            revalidate();
            repaint();
            inputField.requestFocusInWindow();
        });
    }

    // === СЕТЕВЫЕ МЕТОДЫ ===

    private void connectToServer() {
        String host = hostField.getText().trim();
        String portText = portField.getText().trim();

        if (host.isEmpty() || portText.isEmpty()) {
            showError("Заполните все поля подключения");
            return;
        }

        try {
            int port = Integer.parseInt(portText);

            socket = new Socket(host, port);
            output = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
            input = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));

            connected = true;

            connectButton.setEnabled(false);
            authButton.setEnabled(true);
            disconnectButton.setEnabled(true);

            updateStatus("Подключено к " + host + ":" + port, COLOR_CONNECTED);
            appendOutput("✓ Подключено к серверу: " + host + ":" + port + "\n");

            if (messageReceiver == null || messageReceiver.isShutdown()) {
                messageReceiver = Executors.newSingleThreadExecutor();
            }

            messageReceiver.execute(this::receiveMessages);

        } catch (NumberFormatException e) {
            showError("Неверный формат порта");
        } catch (UnknownHostException e) {
            showError("Неизвестный хост: " + host);
        } catch (IOException e) {
            showError("Ошибка подключения: " + e.getMessage());
        }
    }

    private void authenticate() {
        String username = userField.getText().trim();
        String password = new String(passField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            showError("Введите имя пользователя и пароль");
            return;
        }

        try {
            output.println(ProtocolConstants.CMD_AUTH +
                    ProtocolConstants.DELIMITER + username +
                    ProtocolConstants.DELIMITER + password);
            updateStatus("Аутентификация...", COLOR_CONNECTED);
        } catch (Exception e) {
            appendOutput("✗ Ошибка аутентификации: " + e.getMessage() + "\n");
        }
    }

    private void receiveMessages() {
        try {
            String message;
            while (connected && (message = input.readLine()) != null) {
                processServerMessage(message);
            }
        } catch (IOException e) {
            if (connected) {
                SwingUtilities.invokeLater(() -> {
                    appendOutput("\n✗ Соединение с сервером разорвано\n");
                    disconnect();
                });
            }
        }
    }

    private void processServerMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            if (message.startsWith(ProtocolConstants.RESP_OK + ProtocolConstants.DELIMITER)) {
                String content = message.substring((ProtocolConstants.RESP_OK + ProtocolConstants.DELIMITER).length());
                // Если сервер прислал маркер AUTH -> успешная аутентификация
                if ("AUTH".equals(content)) {
                    handleSuccessfulAuth();
                } else {
                    // Вывод команды: добавляем перевод строки, т.к. сервер шлёт построчно
                    appendOutput(content + System.lineSeparator());
                }
            } else if (message.startsWith(ProtocolConstants.RESP_ERROR + ProtocolConstants.DELIMITER)) {
                String error = message.substring((ProtocolConstants.RESP_ERROR + ProtocolConstants.DELIMITER).length());
                appendOutput("✗ Ошибка: " + error + "\n");
                updateStatus("Ошибка: " + error, COLOR_ERROR);
            } else {
                // Неведомое сообщение — просто выводаем
                appendOutput(message + "\n");
            }
        });
    }

    private void handleSuccessfulAuth() {
        showConsolePanel();

        inputField.setEnabled(true);
        JButton sendButton = (JButton) inputField.getClientProperty("sendButton");
        if (sendButton != null) {
            sendButton.setEnabled(true);
        }

        updateStatus("Аутентификация успешна - Готов к работе", COLOR_AUTHENTICATED);
        appendOutput("✓ Аутентификация успешна. Добро пожаловать!\n");
        appendOutput("Введите команды ниже:\n");
        appendOutput("----------------------------------------\n");

        inputField.requestFocusInWindow();
    }

    private void sendCommand() {
        if (!connected || !inputField.isEnabled()) {
            return;
        }

        String command = inputField.getText().trim();
        if (command.isEmpty()) {
            return;
        }

        try {
            appendOutput("> " + command + "\n");
            output.println(ProtocolConstants.CMD_COMMAND + ProtocolConstants.DELIMITER + command);
            inputField.setText("");
            inputField.requestFocusInWindow();
        } catch (Exception e) {
            appendOutput("✗ Ошибка отправки команды: " + e.getMessage() + "\n");
        }
    }

    // === ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ===

    private void appendOutput(String text) {
        SwingUtilities.invokeLater(() -> {
            outputArea.append(text);
            outputArea.setCaretPosition(outputArea.getDocument().getLength());
        });
    }

    private void updateStatus(String message, Color color) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(" " + message + " ");
            statusLabel.setBackground(color);
        });
    }

    private void showError(String message) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(this, message, "Ошибка", JOptionPane.ERROR_MESSAGE);
            updateStatus("Ошибка", COLOR_ERROR);
        });
    }

    private void appendToConsole(String text) {
        SwingUtilities.invokeLater(() -> {
            outputArea.append(text);
            outputArea.setCaretPosition(outputArea.getDocument().getLength());
        });
    }

    private void disconnect() {
        appendToConsole("Отключение от сервера...\n");

        connected = false;

        try {
            if (output != null) {
                try {
                    output.println(ProtocolConstants.CMD_DISCONNECT);
                    output.flush();
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}

        try {
            if (input != null) {
                try { input.close(); } catch (IOException ignored) {}
                input = null;
            }
        } catch (Exception ignored) {}

        try {
            if (output != null) {
                output.close();
                output = null;
            }
        } catch (Exception ignored) {}

        try {
            if (socket != null && !socket.isClosed()) {
                try {
                    socket.shutdownInput();
                } catch (Exception ignored) {}
                try {
                    socket.shutdownOutput();
                } catch (Exception ignored) {}
                try { socket.close(); } catch (Exception ignored) {}
                socket = null;
            }
        } catch (Exception ignored) {}

        // Корректно завершить messageReceiver (и пометить null чтобы создать новый при следующем подключении)
        if (messageReceiver != null && !messageReceiver.isShutdown()) {
            messageReceiver.shutdownNow();
        }
        messageReceiver = null;
//        try {
//            Thread.sleep(150);
//        } catch (InterruptedException e) {
//            throw new RuntimeException(e);
//        }

        SwingUtilities.invokeLater(() -> {
            showAuthPanel();
            connectButton.setEnabled(true);
            authButton.setEnabled(false);
            disconnectButton.setEnabled(false);
            inputField.setEnabled(false);
            inputField.setText("");
        });

        appendToConsole("Отключено от сервера.\n");
    }

    @Override
    public void dispose() {
        disconnect();
        if (messageReceiver != null && !messageReceiver.isShutdown()) {
            messageReceiver.shutdownNow();
        }
        super.dispose();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                UIManager.put("Button.foreground", Color.WHITE);
                UIManager.put("Button.font", new Font("Arial", Font.BOLD, 12));
            } catch (Exception e) {
                e.printStackTrace();
            }

            RemoteConsoleClient client = new RemoteConsoleClient();
            client.setVisible(true);
        });
    }

//    private String findHost() {
//        try {
//            return String.valueOf(InetAddress.getLocalHost().getHostAddress());
//        } catch (UnknownHostException e) {
//            e.printStackTrace();
//            return "127.0.0.1";
//        }
//    }

}
