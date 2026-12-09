# 基础镜像：alpine（镜像源可正常拉取）+ OpenJDK 17 JRE（系统包安装）
FROM alpine:3.20
RUN apk add --no-cache openjdk17-jre tzdata && \
    ln -sf /usr/share/zoneinfo/Asia/Shanghai /etc/localtime
WORKDIR /app
# 复制打好的 jar 包
COPY target/parking-management-1.0.0.jar app.jar
# 容器启动命令
ENTRYPOINT ["java","-jar","app.jar"]
