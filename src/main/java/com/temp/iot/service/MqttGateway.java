package com.temp.iot.service;

import com.hivemq.client.mqtt.MqttClient;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.hivemq.client.mqtt.mqtt5.message.publish.Mqtt5Publish;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/**
 * Netty-based MQTT client（HiveMQ MQTT Client）：
 * - 非阻塞连接/订阅/发布
 * - 自动重连（内部处理）
 * - 统一管理资源，应用退出时及时释放
 */
@Component
public class MqttGateway {

    @Value("${app.mqtt.enabled:true}")
    private boolean enabled;

    @Value("${app.mqtt.broker-host:127.0.0.1}")
    private String host;

    @Value("${app.mqtt.broker-port:1883}")
    private int port;

    @Value("${app.mqtt.client-id:iot-remote-ops}")
    private String clientId;

    @Value("${app.mqtt.username:}")
    private String username;

    @Value("${app.mqtt.password:}")
    private String password;

    @Value("${app.mqtt.fail-fast:false}")
    private boolean failFast;

    private volatile Mqtt5AsyncClient client;
    private final AtomicBoolean starting = new AtomicBoolean(false);

    public CompletableFuture<Void> startIfNeeded() {
        if (!enabled) return CompletableFuture.completedFuture(null);
        if (client != null && client.getState().isConnected()) return CompletableFuture.completedFuture(null);
        if (!starting.compareAndSet(false, true)) return CompletableFuture.completedFuture(null);

        try {
            var builder = MqttClient.builder()
                    .useMqttVersion5()
                    .identifier(clientId + "-cloud")
                    .serverHost(host)
                    .serverPort(port)
                    .automaticReconnectWithDefaultConfig();

            if (username != null && !username.isBlank()) {
                builder = builder.simpleAuth()
                        .username(username)
                        .password(password == null ? new byte[0] : password.getBytes(StandardCharsets.UTF_8))
                        .applySimpleAuth();
            }

            client = builder.buildAsync();
            return client.connectWith()
                    .keepAlive(60)
                    .cleanStart(true)
                    .send()
                    .thenAccept(ca -> {
                    })
                    .whenComplete((ok, ex) -> starting.set(false))
                    .toCompletableFuture();
        } catch (Exception e) {
            starting.set(false);
            if (failFast) throw new RuntimeException("MQTT start failed", e);
            return CompletableFuture.failedFuture(e);
        }
    }

    public CompletableFuture<Void> subscribe(String topicFilter, BiConsumer<String, byte[]> onMessage) {
        if (!enabled) return CompletableFuture.completedFuture(null);
        return startIfNeeded().thenCompose(v ->
                client.subscribeWith()
                        .topicFilter(topicFilter)
                        .qos(MqttQos.AT_LEAST_ONCE)
                        .callback(p -> {
                            ByteBuffer bb = p.getPayload().orElse(ByteBuffer.allocate(0));
                            byte[] bytes = new byte[bb.remaining()];
                            bb.get(bytes);
                            onMessage.accept(p.getTopic().toString(), bytes);
                        })
                        .send()
                        .thenAccept(sa -> {
                        })
                        .toCompletableFuture()
        );
    }

    public CompletableFuture<Void> publish(String topic, byte[] payload) {
        if (!enabled) return CompletableFuture.failedFuture(new IllegalStateException("MQTT disabled"));
        return startIfNeeded().thenCompose(v ->
                client.publishWith()
                        .topic(topic)
                        .qos(MqttQos.AT_LEAST_ONCE)
                        .payload(payload)
                        .send()
                        .thenAccept(pa -> {
                        })
                        .toCompletableFuture()
        );
    }

    @PreDestroy
    public void shutdown() {
        enabled = false;
        try {
            var c = client;
            if (c != null) {
                // HiveMQ client API: disconnect() 返回 CompletableFuture
                c.disconnect()
                        .toCompletableFuture()
                        .orTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
                        .exceptionally(ex -> null)
                        .join();
            }
        } catch (Exception ignored) {

        }
    }
}
