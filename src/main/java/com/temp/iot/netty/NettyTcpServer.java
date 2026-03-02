package com.temp.iot.netty;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.LineBasedFrameDecoder;
import io.netty.handler.codec.string.StringDecoder;
import io.netty.handler.codec.string.StringEncoder;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 预留：若未来需要非 MQTT 协议设备，可在此扩展 Netty TCP 网关。
 * 当前仅提供最小回显示例，默认关闭（app.netty.enabled=false）。
 */
@Component
public class NettyTcpServer {

  @Value("${app.netty.enabled:false}")
  private boolean enabled;

  @Value("${app.netty.port:9000}")
  private int port;

  private EventLoopGroup boss;
  private EventLoopGroup worker;
  private Channel serverChannel;

  @PostConstruct
  public void start() throws InterruptedException {
    if (!enabled) return;

    boss = new NioEventLoopGroup(1);
    worker = new NioEventLoopGroup();
    var b = new ServerBootstrap();
    b.group(boss, worker)
        .channel(NioServerSocketChannel.class)
        .childHandler(new ChannelInitializer<SocketChannel>() {
          @Override
          protected void initChannel(SocketChannel ch) {
            ch.pipeline()
                .addLast(new LineBasedFrameDecoder(4096))
                .addLast(new StringDecoder(StandardCharsets.UTF_8))
                .addLast(new StringEncoder(StandardCharsets.UTF_8))
                .addLast(new SimpleChannelInboundHandler<String>() {
                  @Override
                  protected void channelRead0(ChannelHandlerContext ctx, String msg) {
                    ctx.writeAndFlush("ACK:" + msg + "\n");
                  }
                });
          }
        });

    serverChannel = b.bind(port).sync().channel();
  }

  @PreDestroy
  public void stop() {
    if (!enabled) return;
    if (serverChannel != null) serverChannel.close();
    if (worker != null) worker.shutdownGracefully();
    if (boss != null) boss.shutdownGracefully();
  }
}
