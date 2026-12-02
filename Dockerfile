FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml ./
COPY src/ ./src/
RUN mvn --batch-mode --no-transfer-progress package

FROM tomcat:9.0-jre21-temurin AS servlet

FROM php:8.4-apache-bookworm
RUN apt-get update \
    && apt-get install -y --no-install-recommends openjdk-17-jre-headless tini \
    && rm -rf /var/lib/apt/lists/* \
    && docker-php-ext-install pdo_mysql \
    && ln -s "$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")" /opt/stagelink-java
ENV JAVA_HOME=/opt/stagelink-java \
    CATALINA_HOME=/usr/local/tomcat \
    CATALINA_BASE=/usr/local/tomcat \
    CATALINA_OPTS="-Xms32m -Xmx256m -XX:ActiveProcessorCount=2 -XX:+ExitOnOutOfMemoryError" \
    PHP_AUTH_URL=http://127.0.0.1:9001 \
    PORT=8080
COPY --from=servlet /usr/local/tomcat /usr/local/tomcat
COPY --from=build /build/target/Stage-Link.war /usr/local/tomcat/webapps/ROOT.war
COPY php/ /opt/stagelink/php/
COPY deploy/apache-php.conf /etc/apache2/sites-available/000-default.conf
COPY deploy/php.ini /usr/local/etc/php/conf.d/stagelink.ini
COPY deploy/start.sh /opt/stagelink/start.sh
RUN printf 'Listen 127.0.0.1:9001\n' > /etc/apache2/ports.conf \
    && printf 'ServerName localhost\n' > /etc/apache2/conf-available/stagelink-server.conf \
    && a2enconf stagelink-server \
    && a2dismod -f mpm_event mpm_worker \
    && a2enmod mpm_prefork \
    && a2dismod -f status autoindex \
    && chmod +x /opt/stagelink/start.sh \
    && bash -n /opt/stagelink/start.sh \
    && find /opt/stagelink/php -name '*.php' -exec php -l '{}' \; \
    && apache2ctl -t -D FOREGROUND \
    && test "$(apache2ctl -M -D FOREGROUND | awk '$1 ~ /^mpm_/ {print $1}')" = mpm_prefork_module
EXPOSE 8080
ENTRYPOINT ["/usr/bin/tini", "-g", "--"]
CMD ["/bin/bash", "/opt/stagelink/start.sh"]
