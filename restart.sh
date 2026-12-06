#!/bin/zsh
# OAT 서버 재시작: 끄기 → 빌드 → 백그라운드 실행
set -e

APP_DIR=~/stm32/oat-server-spring-boot-kotlin
PORT=28080

cd "$APP_DIR"
mkdir -p logs

# 1. 돌고 있는 서버 끄기
if [ -f server.pid ] && kill -0 "$(cat server.pid)" 2>/dev/null; then
  echo "기존 서버 종료 (PID $(cat server.pid))"
  kill "$(cat server.pid)"
  # 완전히 꺼질 때까지 최대 10초 기다리기
  for i in {1..10}; do
    kill -0 "$(cat server.pid)" 2>/dev/null || break
    sleep 1
  done
fi

# 2. 포트가 다른 프로그램에 잡혀 있는지 확인
# 2. 포트를 잡은 프로그램 확인: 우리 서버면 끄고, 다른 프로그램이면 멈추기
PORT_PID=$(lsof -t -i :$PORT -sTCP:LISTEN 2>/dev/null || true)
if [ -n "$PORT_PID" ]; then
  if ps -p "$PORT_PID" -o command= | grep -q "oat-server"; then
    echo "포트 $PORT 에 남아 있던 이전 서버 종료 (PID $PORT_PID)"
    kill "$PORT_PID"
    for i in {1..10}; do
      kill -0 "$PORT_PID" 2>/dev/null || break
      sleep 1
    done
  else
    echo "포트 $PORT 를 다른 프로그램이 쓰고 있어요:"
    lsof -i :$PORT -sTCP:LISTEN
    exit 1
  fi
fi

# 3. 빌드
echo "빌드 중..."
./gradlew bootJar -q

# 4. 실행
JAR=$(ls build/libs/*.jar | grep -v plain | head -1)
nohup java -jar "$JAR" > logs/server.log 2>&1 &
echo $! > server.pid
echo "시작됨: $JAR (PID $(cat server.pid))"
echo "로그 보기: tail -f $APP_DIR/logs/server.log"