package com.guzi.ws;

import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 双向实时推送服务
 * 连接地址格式：
 * - 团长端：ws://localhost:8080/ws/leader/{leaderId}
 * - 买家端：ws://localhost:8080/ws/buyer/{buyerId}
 *
 * 两大真实业务推送场景：
 * 1. 候补买家被自动递补上位时 -> 精准推送给该买家（pushToBuyer）
 * 2. 买家完成合箱补邮支付时 -> 推送给在线团长提醒打包（pushToAllLeaders）
 */
@Slf4j
@Component
@ServerEndpoint("/ws/{role}/{userId}")
public class GuziWebSocketServer {

    /**
     * 使用线程安全的 ConcurrentHashMap 维护所有在线长连接，Key 格式：leader:1 或 buyer:3
     */
    private static final Map<String, Session> SESSION_POOL = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, @PathParam("role") String role, @PathParam("userId") String userId) {
        String key = role + ":" + userId;
        SESSION_POOL.put(key, session);
        log.info("WebSocket 建立长连接: {}, 当前在线总数: {}", key, SESSION_POOL.size());
    }

    @OnClose
    public void onClose(@PathParam("role") String role, @PathParam("userId") String userId) {
        String key = role + ":" + userId;
        SESSION_POOL.remove(key);
        log.info("WebSocket 断开连接: {}, 当前在线总数: {}", key, SESSION_POOL.size());
    }

    @OnError
    public void onError(Session session, Throwable error) {
        log.warn("WebSocket 连接异常: {}", error.getMessage());
    }

    /**
     * 精准推送消息给指定买家（例如：候补递补上位通知）
     */
    public static void pushToBuyer(Long buyerId, String messageJson) {
        sendToKey("buyer:" + buyerId, messageJson);
    }

    /**
     * 广播推送消息给所有在线团长（例如：有新合箱包裹待打包）
     */
    public static void pushToAllLeaders(String messageJson) {
        SESSION_POOL.forEach((key, session) -> {
            if (key.startsWith("leader:")) {
                sendSafe(session, key, messageJson);
            }
        });
    }

    private static void sendToKey(String key, String messageJson) {
        Session session = SESSION_POOL.get(key);
        if (session != null && session.isOpen()) {
            sendSafe(session, key, messageJson);
        } else {
            log.info("目标用户当前未连接 WebSocket，跳过实时弹窗推送（已落库记录）: key={}", key);
        }
    }

    private static void sendSafe(Session session, String key, String messageJson) {
        try {
            session.getBasicRemote().sendText(messageJson);
            log.info("WebSocket 推送成功 -> {}, 内容: {}", key, messageJson);
        } catch (IOException ex) {
            log.warn("WebSocket 推送失败 -> {}", key, ex);
        }
    }
}
