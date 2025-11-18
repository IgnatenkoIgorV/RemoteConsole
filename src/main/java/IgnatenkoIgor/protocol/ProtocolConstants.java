package IgnatenkoIgor.protocol;

public class ProtocolConstants {
    // Команды от клиента к серверу
    public static final String CMD_AUTH = "AUTH";
    public static final String CMD_COMMAND = "CMD";
    public static final String CMD_DISCONNECT = "BYE";

    // Ответы от сервера к клиенту
    public static final String RESP_OK = "OK";
    public static final String RESP_ERROR = "ERROR";

    // Разделитель в сообщениях (простой, учти: если команды/параметры содержат ":", нужно экранирование)
    public static final String DELIMITER = ":";

    // Коды ошибок (пример)
    public static final String ERROR_AUTH_FAILED = "AUTH_FAILED";
    public static final String ERROR_PROCESS_NOT_STARTED = "PROCESS_NOT_STARTED";
    public static final String ERROR_NOT_AUTHENTICATED = "NOT_AUTHENTICATED";
}
