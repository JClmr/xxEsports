# 服务器体检记录

这不是教程，是作者当时那台机器的体检单，留作参考；你的机器按 `server/README.md` 来。

- 目标主机：`YOUR_SERVER_IP`（内网），和当前电脑同一个 `/24` 网段，ping 得通。
- 初始只读探测：只有 `22/tcp` 开着，banner 是 `SSH-2.0-OpenSSH_9.6p1 Ubuntu-3ubuntu13.19`；80/443/8080/5432/6379/9000 都没业务。
- 账号：`你的运维用户`（sudo 要密码；密码、密钥不进仓库）。
- 系统：Ubuntu 24.04.5 LTS，Linux 6.8.0-139-generic，x86_64。
- 资源：12 核，14 GiB 内存，4 GiB swap，根分区 468 GB（约 437 GB 可用）。
- 装的软件：`docker.io 29.1.3`、`docker-compose-v2 2.40.3`、`openjdk-21-jre-headless 21.0.13.1`、`postgresql 16`、`redis-server 7.0.15`、`pg_dump/psql`。
- Docker Hub 拉镜像失败（`registry-1.docker.io` 的 IPv6 地址超时），于是没用容器，改用原生 PostgreSQL / Redis + systemd；Spring Boot 跑在 JRE 21 上。
- 部署目录：`/home/<你的用户>/xx-esports`（`deploy/xxesports.service` 里现在写的是 `/opt/xx-esports`，按你的来）。
- systemd 服务：`xxesports.service`、`postgresql.service`、`redis-server.service`，都是 `active`。
- 端口：`127.0.0.1:5432` PostgreSQL、`127.0.0.1:6379` Redis、`*:8080` 后端、`0.0.0.0:22` SSH。
- 防火墙：`ufw` 当时是 `inactive`，路由器也没做 8080 映射；部署阶段没动防火墙规则。
- 健康检查：`curl http://127.0.0.1:8080/actuator/health` 和局域网访问都返回 `UP`。
