package IgnatenkoIgor.server;

import IgnatenkoIgor.protocol.ProtocolConstants;

import java.io.*;
import java.net.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Process cmdProcess;
    private volatile boolean authenticated = false;
    private final Map<String, String> users;
    private final ExecutorService processOutputReader;
    private final Consumer<ClientHandler> onCloseCallback;

    public ClientHandler(Socket socket, Map<String, String> users, Consumer<ClientHandler> onCloseCallback) {
        this.socket = socket;
        this.users = users;
        this.onCloseCallback = onCloseCallback;
        this.processOutputReader = Executors.newSingleThreadExecutor();
    }

    @Override
    public void run() {
        System.out.println("Обработчик запущен для: " + socket.getInetAddress());

        try {
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            String message;
            while ((message = in.readLine()) != null) {
                processClientMessage(message);
            }
        } catch (IOException e) {
            System.out.println("Клиент отключился: " + socket.getInetAddress() + " (" + e.getMessage() + ")");
        } finally {
            closeConnection();
        }
    }

    private void processClientMessage(String message) {
        try {
            String[] parts = message.split(ProtocolConstants.DELIMITER, 3);
            String command = parts[0];

            switch (command) {
                case ProtocolConstants.CMD_AUTH:
                    if (parts.length >= 3) {
                        handleAuth(parts[1], parts[2]);
                    } else {
                        sendError("Неверный формат аутентификации");
                    }
                    break;

                case ProtocolConstants.CMD_COMMAND:
                    if (parts.length >= 2) {
                        int i = message.indexOf(":");
                        handleCommand(message.substring(i + 1));
                    } else {
                        sendError("Неверный формат команды");
                    }
                    break;

                case ProtocolConstants.CMD_DISCONNECT:
                    System.out.println("Клиент запросил отключение: " + socket.getInetAddress());
                    closeConnection();
                    break;

                default:
                    sendError("Неизвестная команда: " + command);
            }
        } catch (Exception e) {
            sendError("Ошибка обработки сообщения: " + e.getMessage());
        }
    }

    private void handleAuth(String username, String password) {
        if (users.containsKey(username) && users.get(username).equals(password)) {
            authenticated = true;
            if (startCmdProcess()) {
                sendOk("AUTH"); // клиент поймёт, что аутентификация прошла
                System.out.println("Аутентификация успешна: " + username + " from " + getClientInfo());
            } else {
                sendError(ProtocolConstants.ERROR_PROCESS_NOT_STARTED);
            }
        } else {
            sendError(ProtocolConstants.ERROR_AUTH_FAILED);
            System.out.println("Неудачная аутентификация: " + username + " from " + getClientInfo());
        }
    }

    private boolean startCmdProcess() {
        try {
            ProcessBuilder pb = new ProcessBuilder("cmd.exe", "/K", "chcp 866");
            pb.redirectErrorStream(true);
            cmdProcess = pb.start();

            OutputStream cmdInput = cmdProcess.getOutputStream();
            cmdInput.write("chcp 866\r\n".getBytes("CP866"));
            cmdInput.flush();

            processOutputReader.execute(this::readProcessOutput);
            return true;
        } catch (IOException e) {
            System.err.println("Ошибка запуска cmd.exe: " + e.getMessage());
            return false;
        }
    }

    private void readProcessOutput() {
        Charset cs = Charset.forName("CP866"); // для русской консоли
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(cmdProcess.getInputStream(), cs))) {

            String line;
            while ((line = reader.readLine()) != null && cmdProcess.isAlive()) {
                sendOk(line);
            }

        } catch (IOException e) {
            if (authenticated) {
                sendError("Ошибка чтения вывода процесса: " + e.getMessage());
            }
        }
    }

    private void handleCommand(String command) {
        if (!authenticated) {
            sendError(ProtocolConstants.ERROR_NOT_AUTHENTICATED);
            return;
        }

        if (cmdProcess == null || !cmdProcess.isAlive()) {
            sendError(ProtocolConstants.ERROR_PROCESS_NOT_STARTED);
            return;
        }

        try {
            OutputStream cmdInput = cmdProcess.getOutputStream();

            cmdInput.write((command + "\r\n").getBytes("CP866"));
            cmdInput.flush();
        } catch (IOException e) {
            sendError("Ошибка выполнения команды: " + e.getMessage());
        }
    }

    private synchronized void sendOk(String message) {
        if (out != null) {
            out.println(ProtocolConstants.RESP_OK + ProtocolConstants.DELIMITER + (message == null ? "" : message));
        }
    }

    private synchronized void sendError(String message) {
        if (out != null) {
            out.println(ProtocolConstants.RESP_ERROR + ProtocolConstants.DELIMITER + (message == null ? "" : message));
        }
    }

    public void closeConnection() {
        // предотвращаем двойное закрытие
        if (socket == null || socket.isClosed()) {
            notifyClosed();
            return;
        }

        System.out.println("Закрытие соединения с " + getClientInfo());
        authenticated = false;

        try {
            // останавливаем поток чтения вывода
            if (processOutputReader != null && !processOutputReader.isShutdown()) {
                processOutputReader.shutdownNow();
                if (!processOutputReader.awaitTermination(1, TimeUnit.SECONDS)) {
                    System.out.println("Executor не завершился вовремя, принудительное завершение.");
                }
            }

            // корректно завершаем процесс cmd
            if (cmdProcess != null) {
                cmdProcess.destroy();
                if (!cmdProcess.waitFor(500, TimeUnit.MILLISECONDS)) {
                    cmdProcess.destroyForcibly();
                }
                cmdProcess = null;
            }

            if (in != null) try { in.close(); } catch (IOException ignored) {}
            if (out != null) out.close();

            if (!socket.isClosed()) socket.close();

            System.out.println("Соединение закрыто: " + getClientInfo());

        } catch (Exception e) {
            System.err.println("Ошибка при закрытии соединения: " + e.getMessage());
        } finally {
            notifyClosed();
        }
    }

    private void notifyClosed() {
        if (onCloseCallback != null) {
            onCloseCallback.accept(this);
        }
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public String getClientInfo() {
        return socket.getInetAddress() + ":" + socket.getPort();
    }
}
