# 服务器体检记录

2026-12-28，第一次部署前的检查。

- 机器在内网，和开发机同一个网段，ping 通
- 初始只开着 22 端口。SSH banner：`SSH-2.0-OpenSSH_9.6p1 Ubuntu-3ubuntu13.19`
- Ubuntu 24.04.5 LTS，内核 6.8.0-139-generic，x86_64
- 12 核，14 GiB 内存，4 GiB swap。根分区 468 GB，可用约 437 GB
- 装了 openjdk-21-jre-headless、postgresql 16、redis-server 7.0.15、docker.io 29.1.3、pg_dump/psql
- Docker Hub 拉镜像超时（registry-1.docker.io 的 IPv6 地址不通），所以没用容器，PostgreSQL 和 Redis 直接用宿主机的，Spring Boot 用 systemd 跑
- 部署目录 `/home/<user>/xx-esports`
- systemd：`xxesports.service`、`postgresql.service`、`redis-server.service`，都是 active
- 监听：127.0.0.1:5432、127.0.0.1:6379、*:8080、0.0.0.0:22
- ufw 当时没开，路由器没做 8080 映射
- `curl http://127.0.0.1:8080/actuator/health` 返回 `{"status":"UP"}`，局域网访问也是
