# Dockerfile
FROM postgres:16

ENV POSTGRES_DB=fokusflow
ENV POSTGRES_USER=fokusflow
ENV POSTGRES_PASSWORD=f3r13n

COPY datenbank/init.sql /docker-entrypoint-initdb.d/init.sql