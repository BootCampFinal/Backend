# 미정(美定) Backend

서버 코드, DB 마이그레이션, API를 두는 레포. Spring Boot, Java 21.

- 기획과 기능 규칙은 Docs 레포에 있다. 이 레포 옆에 `docs` 폴더로 받는다.
- API와 DB 테이블의 원본은 이 레포의 코드와 마이그레이션 파일이다.

## 실행 방법

필요한 것: JDK 21, MySQL 8.4

| 환경변수 | 기본값 | 설명 |
|---|---|---|
| `SPRING_DATASOURCE_PASSWORD` | 없음 (필수) | MySQL 비밀번호 |
| `SPRING_DATASOURCE_USERNAME` | `root` | MySQL 사용자 |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/mijeong?createDatabaseIfNotExist=true` | `mijeong` DB가 없으면 만든다 |
| `SPRINGDOC_APIDOCS_ENABLED` | `false` | `true`면 API 문서를 연다. 배포한 서버에는 넣지 않는다 |
| `FRONTEND_ORIGINS` | `http://localhost:3000` | WebSocket 연결을 받아 줄 화면 주소. 여러 개면 쉼표로 나눈다. 첫 번째 주소는 소셜 로그인이 끝난 뒤 돌아갈 곳이다. 배포한 서버에는 실제 화면 주소를 넣는다 |
| `SERVER_SERVLET_SESSION_COOKIE_SECURE` | 없음 | 배포한 서버에는 `true`를 넣는다. 로그인 쿠키와 CSRF 쿠키를 https에서만 보낸다. 앞의 CloudFront와 ALB가 서버에는 http로 넘겨주어 저절로 켜지지 않는다 |
| `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET` | 없음 | 카카오 로그인의 REST API 키와 Client Secret. 둘 다 있어야 켜진다 |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | 없음 | 구글 로그인의 OAuth 클라이언트 ID와 비밀번호. 둘 다 있어야 켜진다 |
| `TOUR_API_KEY` | 없음 | TourAPI 인증키(Decoding 키). 관광지를 새 자료로 바꿀 때만 필요하다. 평소에는 넣지 않는다 |
| `PLACE_SEED` | `true` | 서버를 켤 때 장소 자료가 비어 있으면 채운다. `false`면 채우지 않는다 |

카카오와 구글 로그인을 쓰려면 각 개발자 사이트에 돌아올 주소(Redirect URI)를 `화면 주소/login/oauth2/code/kakao`, `화면 주소/login/oauth2/code/google`로 등록한다. 개발할 때는 `http://localhost:3000`이다. 화면 서버가 `/oauth2`와 `/login/oauth2`를 이 서버로 넘겨줘야 한다.

### IntelliJ

1. `File > Open`에서 이 폴더를 열고 Gradle 프로젝트로 불러온다.
2. `Settings > Build, Execution, Deployment > Build Tools > Gradle`의 Gradle JVM을 21로 고른다.
3. `MijeongApplication`의 실행 설정에서 Environment variables에 `SPRING_DATASOURCE_PASSWORD=내 비밀번호`를 넣는다.
4. `MijeongApplication`을 실행한다. 주소는 http://localhost:8080 이고, 아직 API가 없어 404가 나오면 정상이다.

### 터미널 (PowerShell)

```powershell
$env:SPRING_DATASOURCE_PASSWORD = "내 비밀번호"
.\gradlew.bat bootRun
.\gradlew.bat build   # 빌드와 테스트
.\gradlew.bat test --tests "*ArchitectureTest"   # 구조 검사만. MySQL 없이 된다
```

### Docker로 한 번에 켜기

배포할 때와 같은 이미지로 화면, 서버, DB를 함께 켠다. Docker Desktop이 켜져 있고, Frontend 레포가 이 레포 옆에 `frontend` 폴더로 있어야 한다. 개발용 서버(`npm run dev`)는 3000번을 같이 쓰므로 먼저 끈다.

1. `deploy/.env.example`을 `deploy/.env`로 복사해 채운다. 채운 파일은 커밋하지 않는다.
2. 켠다. 주소는 http://localhost:3000 이다.

   ```powershell
   docker compose -f deploy/compose.yml up --build
   ```

끌 때는 `docker compose -f deploy/compose.yml down`이고, DB는 남는다. 끝에 `-v`를 붙이면 DB까지 지운다.

서버가 살아 있는지는 `/actuator/health`로 본다. 배포하면 ALB가 8080 포트의 이 주소를 확인한다. 처음 켤 때 장소 자료를 넣는 동안에는 503이고, 다 넣으면 200이다.

### API 문서

Frontend의 API 타입을 만들 때 쓴다. `SPRINGDOC_APIDOCS_ENABLED=true`를 넣고 서버를 켜면 http://localhost:8080/v3/api-docs 에서 OpenAPI JSON이 열린다. Controller를 더하면 저절로 나온다.

### 제주 장소 자료

**따로 할 일은 없다.** 서버를 켤 때 `public_places`가 비어 있으면(100곳이 안 되면) 레포에 있는 `src/main/resources/data/jeju-places.csv.gz`로 저절로 채운다. 처음 켤 때 한 번만 넣고, 로그에 「비어 있던 장소 자료를 채웠습니다」가 나온다. 인증키는 필요 없다.

- 파일에는 2026년 9월 상가정보 30,775곳과 2026년 12월 29일에 받은 관광지 849곳이 있다. 쓸 업종만 골라 둔 것이다.
- 상가정보와 관광지를 따로 보고, 100곳이 안 되는 쪽만 채운다. 테스트를 중간에 꺼서 시험용 장소가 몇 곳 남아 있어도 채운다. 이미 채운 자료는 덮어쓰지 않는다. 그래서 파일이 새로 바뀌어도 이미 채운 DB는 그대로다.
- 레포를 공개로 바꾸기 전에 두 자료의 이용 조건을 확인한다.

### 장소를 새 자료로 바꾸기

더 새로운 자료가 필요할 때만 한다. 아래 명령을 실행할 때만 넣고 끝난다. 받은 원본 파일과 인증키는 커밋하지 않는다.

1. **상가정보:** 공공데이터포털에서 「소상공인시장진흥공단_상가(상권)정보」를 받아 레포 밖에 압축을 풀고, 제주 CSV의 위치를 적는다.

   ```powershell
   .\gradlew.bat bootRun --args="--spring.profiles.active=import --import.source=STORE --import.file='C:\받은 곳\소상공인시장진흥공단_상가(상권)정보_제주_202609.csv'"
   ```

2. **관광지:** 환경변수 `TOUR_API_KEY`를 넣고 실행한다.

   ```powershell
   .\gradlew.bat bootRun --args="--spring.profiles.active=import --import.source=TOUR"
   ```

- 「자료를 넣었습니다」가 나오면 끝난 것이다. 2026년 9월 상가정보는 30,775곳, 관광지는 약 850곳이 들어간다.
- 새 자료로 다시 실행하면 있던 곳은 덮어쓰고, 새 자료에 없는 곳은 영업하지 않는 곳(`is_open = 0`)으로 바꾼다. 일부만 담긴 파일을 넣으면 나머지가 모두 닫히므로 받은 파일을 줄이지 않는다.
- 실패하면 아무것도 바뀌지 않는다. 제주가 아닌 자료가 섞여 있으면 멈춘다.
- 넣는 업종과 태그는 `PlaceCategory`에 있다.

## 폴더

기능 폴더는 그 기능을 만들 때 `com.mijeong` 아래에 더하고, 안을 `presentation`, `application`, `domain`, `infrastructure`로 나눈다. 이름과 의존 방향은 Docs의 `conventions.md`를 따르고, `ArchitectureTest`가 검사한다. DB 마이그레이션은 `src/main/resources/db/migration/`에 둔다.
