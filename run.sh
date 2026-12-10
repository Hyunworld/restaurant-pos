#!/bin/sh
# 컴파일 후 실행 (이 파일이 있는 폴더 기준)
cd "$(dirname "$0")" || exit 1
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name "*.java") || { echo "컴파일 실패: JDK 17 이상이 설치되어 있는지 확인하세요."; exit 1; }
java -cp out restaurant.RestaurantApp
