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

### API 문서

Frontend의 API 타입을 만들 때 쓴다. `SPRINGDOC_APIDOCS_ENABLED=true`를 넣고 서버를 켜면 http://localhost:8080/v3/api-docs 에서 OpenAPI JSON이 열린다. Controller를 더하면 저절로 나온다.

## 폴더

기능 폴더는 그 기능을 만들 때 `com.mijeong` 아래에 더하고, 안을 `presentation`, `application`, `domain`, `infrastructure`로 나눈다. 이름과 의존 방향은 Docs의 `conventions.md`를 따르고, `ArchitectureTest`가 검사한다. DB 마이그레이션은 `src/main/resources/db/migration/`에 둔다.
