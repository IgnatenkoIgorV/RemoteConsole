package IgnatenkoIgor.server;

import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class RemoteConsoleServer {
    private static final int PORT = 8888;
    private ServerSocket serverSocket;
    private final ExecutorService threadPool;
    private final Map<String, String> users;
    private final List<ClientHandler> activeClients;

    public static void main(String[] args) {
        new RemoteConsoleServer().start();
    }

    public RemoteConsoleServer() {
        this.threadPool = Executors.newCachedThreadPool();
        this.activeClients = Collections.synchronizedList(new ArrayList<>());
        this.users = new ConcurrentHashMap<>();
        initializeUsers();
    }

    private void initializeUsers() {
        users.put("Name", "123");
        System.out.println("Загружено пользователей: " + users.size());
    }

    public void start() {
        try (ServerSocket ss = new ServerSocket(PORT)) {
            this.serverSocket = ss;
            System.out.println("Сервер удалённой консоли запущен на порту " + PORT);
            System.out.println("IP: " +
                    InetAddress.getLocalHost().getHostAddress());
            System.out.println("Ожидание подключений...");

            while (!serverSocket.isClosed()) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    System.out.println("Новое подключение: " + clientSocket.getInetAddress());

                    ClientHandler clientHandler = new ClientHandler(clientSocket, users, this::onClientClosed);
                    activeClients.add(clientHandler);

                    threadPool.execute(clientHandler);
                    printServerStatus();
                } catch (IOException e) {
                    if (serverSocket.isClosed()) break;
                    System.err.println("Ошибка при принятии подключения: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("Ошибка сервера: " + e.getMessage());
        } finally {
            shutdown();
        }
    }

    private void onClientClosed(ClientHandler handler) {
        activeClients.remove(handler);
        printServerStatus();
    }

    private void printServerStatus() {
        long authenticatedCount = activeClients.stream()
                .filter(ClientHandler::isAuthenticated)
                .count();

        System.out.printf("Статус сервера: %d подключений (%d аутентифицированы)%n",
                activeClients.size(), authenticatedCount);
    }

    private void shutdown() {
        System.out.println("Завершение работы сервера...");
        // Закрываем клиентские соединения
        for (ClientHandler client : new ArrayList<>(activeClients)) {
            client.closeConnection();
        }
        activeClients.clear();

        // Останавливаем пул
        threadPool.shutdown();
        try {
            if (!threadPool.awaitTermination(5, TimeUnit.SECONDS)) {
                threadPool.shutdownNow();
            }
        } catch (InterruptedException ex) {
            threadPool.shutdownNow();
            Thread.currentThread().interrupt();
        }

        // Закрываем серверный сокет
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Ошибка при закрытии серверного сокета: " + e.getMessage());
        }

        System.out.println("Сервер остановлен");
    }
}


