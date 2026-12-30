# SimpleHome

Paper 서버용 개인 홈 플러그인입니다.

- 플레이어마다 홈 최대 3개 저장
- `/sethome <홈이름>` 현재 위치 저장
- `/home <홈이름>` 홈으로 이동
- `/home` 또는 `/homes` 홈 GUI 열기
- GUI 좌클릭: 이동 / 우클릭: 삭제
- `/delhome <홈이름>` 홈 삭제
- 홈 데이터는 UUID별 `plugins/SimpleHome/homes.yml`에 저장됩니다.

## 빌드
Java 25와 Maven이 필요합니다.

```bash
mvn -B clean package
```

빌드 결과: `target/SimpleHome-1.0.0.jar`

## 설치
JAR 파일을 서버의 `plugins` 폴더에 넣고 서버를 재시작하세요.