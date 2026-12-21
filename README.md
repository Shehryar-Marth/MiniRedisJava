# MiniRedisJava

Ein Redis-inspirierter TCP-Key-Value-Server als Lernprojekt in Java 21.

## Start

```bash
javac MiniRedisServer.java
java MiniRedisServer
```

In einem zweiten Terminal: `nc 127.0.0.1 6380`.

```text
PING
PONG
SET name Ada
OK
GET name
Ada
INCR visits
1
QUIT
BYE
```

## Architektur

Ein ServerSocket nimmt TCP-Verbindungen an. Virtuelle Threads bearbeiten Clients parallel. Eine ConcurrentHashMap speichert Schlüssel und Werte; `compute` ermöglicht atomare Zähleroperationen.

## Funktionen

`PING`, `SET`, `GET`, `DEL`, `EXISTS`, `INCR`, `DECR`, `DBSIZE`, `QUIT`. Der Port ist über `MINIREDIS_PORT` konfigurierbar.

## Tests

`javac MiniRedisServer.java MiniRedisTest.java && java MiniRedisTest`

## Grenzen

Nur lokaler Zugriff, keine Authentifizierung, keine Verschlüsselung, kein Redis-RESP-Protokoll. Daten gehen beim Neustart verloren. Lernprojekt, nicht für den produktiven Einsatz.
