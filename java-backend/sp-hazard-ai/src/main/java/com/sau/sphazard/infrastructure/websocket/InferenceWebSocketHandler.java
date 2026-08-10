package com.sau.sphazard.infrastructure.websocket;

import cn.hutool.json.JSONObject;
import com.sau.sphazard.common.security.AuthUser;
import com.sau.sphazard.modules.recognition.entity.InferenceTask;
import com.sau.sphazard.modules.recognition.mapper.InferenceTaskMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InferenceWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(InferenceWebSocketHandler.class);

    private final Map<String, SessionSubscription> sessions = new ConcurrentHashMap<>();
    private final InferenceTaskMapper inferenceTaskMapper;

    public InferenceWebSocketHandler(InferenceTaskMapper inferenceTaskMapper) {
        this.inferenceTaskMapper = inferenceTaskMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        AuthUser user = (AuthUser) session.getAttributes().get(InferenceWebSocketAuthInterceptor.ATTR_AUTH_USER);
        String taskNo = (String) session.getAttributes().get(InferenceWebSocketAuthInterceptor.ATTR_TASK_NO);
        if (user == null || !StringUtils.hasText(user.getUsername()) || !StringUtils.hasText(taskNo)) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        sessions.put(session.getId(), new SessionSubscription(session, user.getUsername(), taskNo));
        log.info("[WebSocket] 连接建立, sessionId={}, username={}, taskNo={}",
                session.getId(), user.getUsername(), taskNo);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
        log.info("[WebSocket] 连接关闭, sessionId={}, status={}", session.getId(), status);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        log.info("[WebSocket] 收到消息, sessionId={}, payload={}", session.getId(), message.getPayload());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        sessions.remove(session.getId());
        log.error("[WebSocket] 传输异常, sessionId={}, error={}", session.getId(), exception.getMessage());
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    public void pushTaskComplete(String taskNo, String status, Long taskId) {
        InferenceTask task = StringUtils.hasText(taskNo)
                ? inferenceTaskMapper.selectByTaskNo(taskNo)
                : taskId == null ? null : inferenceTaskMapper.selectById(taskId);
        if (task == null || !StringUtils.hasText(task.getTaskNo())) {
            log.warn("[WebSocket] 推送任务结果失败, 未找到任务, taskNo={}, taskId={}", taskNo, taskId);
            return;
        }

        String requestedBy = task.getRequestedBy();
        JSONObject message = new JSONObject();
        message.set("type", "task_complete");
        message.set("taskNo", task.getTaskNo());
        message.set("status", status);
        message.set("taskId", task.getId());
        message.set("progress", "SUCCESS".equals(status) || "FAILED".equals(status) ? 100 : 50);
        message.set("message", "SUCCESS".equals(status) ? "识别任务已完成" : "识别任务执行失败");
        message.set("timestamp", System.currentTimeMillis());

        String payload = message.toString();
        int deliveredCount = 0;
        for (SessionSubscription subscription : sessions.values()) {
            if (!subscription.matches(requestedBy, task.getTaskNo())) {
                continue;
            }
            if (!subscription.session().isOpen()) {
                continue;
            }
            try {
                subscription.session().sendMessage(new TextMessage(payload));
                deliveredCount += 1;
            } catch (IOException ex) {
                log.error("[WebSocket] 推送失败, sessionId={}, error={}",
                        subscription.session().getId(), ex.getMessage());
            }
        }
        log.info("[WebSocket] 推送任务结果, taskNo={}, status={}, username={}, delivered={}",
                task.getTaskNo(), status, requestedBy, deliveredCount);
    }

    private record SessionSubscription(WebSocketSession session, String username, String taskNo) {
        private boolean matches(String requestedBy, String currentTaskNo) {
            if (!StringUtils.hasText(currentTaskNo) || !currentTaskNo.equals(taskNo)) {
                return false;
            }
            if (!StringUtils.hasText(requestedBy)) {
                return true;
            }
            return requestedBy.equals(username);
        }
    }
}
