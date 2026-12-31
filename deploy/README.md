# AWS 배포 안내

EC2 서버 한 대에 Nginx, Backend, Frontend, MySQL을 함께 둔다. 처음 배포는 1번부터 8번까지 순서대로 한다.

```
브라우저 ── HTTPS ──▶ Nginx ──┬─ /api, /oauth2, /login/oauth2 ──▶ Backend (8080)  ──▶ MySQL (3306)
                             └─ 나머지 ────────────────────────▶ Frontend (3000)
```

인터넷에는 80과 443만 열린다. 8080, 3000, 3306은 서버 안에서만 쓴다.

| 이 폴더의 파일 | 서버에서 둘 곳 |
|---|---|
| `nginx.conf` | `/etc/nginx/sites-available/mijeong` |
| `mijeong-backend.service` | `/etc/systemd/system/` |
| `mijeong-frontend.service` | `/etc/systemd/system/` |
| `backend.env.example` | `/etc/mijeong/backend.env` (값을 채운다) |

> **비밀번호, 키, 서버 접속 키(`.pem`)는 커밋, 이슈, 채팅에 적지 않는다.** 값은 서버의 파일에만 둔다.

## 1. 준비

- [ ] AWS 계정 (루트 계정에 2단계 인증)
- [ ] 요금 알림: Billing → Budgets → 월 예산과 받을 이메일. **서버를 만들기 전에 한다**
- [ ] 팀원 계정: IAM Identity Center 또는 IAM 사용자. 루트 계정은 나눠 쓰지 않는다
- [ ] 도메인 1개
- [ ] `main`에 배포할 코드 넣기: Backend와 Frontend에서 `develop` → `main` PR을 머지한다

## 2. AWS에서 만들기

리전은 **서울(ap-northeast-2)** 을 고른다.

1. **EC2 → 인스턴스 시작**
   - 이미지: Ubuntu Server 24.04 LTS (64비트 x86)
   - 유형: `t3.medium` (메모리 4GB)
   - 키 페어: 새로 만들어 `.pem` 파일을 안전한 곳에 보관한다
   - 스토리지: 30GB gp3
2. **보안 그룹** 인바운드 규칙

   | 포트 | 소스 | 용도 |
   |---|---|---|
   | 22 | 팀원 IP만 | 서버 접속 |
   | 80 | 0.0.0.0/0 | HTTP (HTTPS로 넘김) |
   | 443 | 0.0.0.0/0 | HTTPS |

3. **탄력적 IP** → 주소 할당 → 만든 인스턴스에 연결
4. **도메인**의 A 레코드를 탄력적 IP로 지정

접속 (내 PC의 PowerShell):

```powershell
ssh -i "C:\키 있는 곳\키.pem" ubuntu@탄력적IP
```

아래 명령은 모두 **서버 안에서** 실행한다.

## 3. 프로그램 설치

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y openjdk-21-jdk-headless mysql-server nginx git certbot python3-certbot-nginx
curl -fsSL https://deb.nodesource.com/setup_24.x -o nodesource_setup.sh
sudo bash nodesource_setup.sh
sudo apt install -y nodejs
```

버전 확인. Node는 24.15 이상, MySQL은 8.0이어야 한다. 다르면 배포하기 전에 팀에 알린다.

```bash
java -version
node -v
mysql --version
```

빌드할 때 메모리가 모자라지 않게 스왑 2GB를 만든다.

```bash
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
```

## 4. 코드 받기

앱만 실행하는 계정 `mijeong`을 만든다.

```bash
sudo adduser --disabled-password --gecos "" mijeong
```

레포가 비공개라서 **읽기 전용 배포 키**를 레포마다 하나씩 만든다. 개인 GitHub 토큰은 서버에 두지 않는다.

```bash
sudo -iu mijeong
mkdir -p ~/.ssh ~/app && chmod 700 ~/.ssh
ssh-keygen -t ed25519 -f ~/.ssh/backend -N ""
ssh-keygen -t ed25519 -f ~/.ssh/frontend -N ""
cat > ~/.ssh/config <<'EOF'
Host github-backend
  HostName github.com
  User git
  IdentityFile ~/.ssh/backend
Host github-frontend
  HostName github.com
  User git
  IdentityFile ~/.ssh/frontend
EOF
cat ~/.ssh/backend.pub
cat ~/.ssh/frontend.pub
```

GitHub의 각 레포 → Settings → Deploy keys → Add deploy key에 해당 `.pub` 내용을 넣는다. **Allow write access는 켜지 않는다.** 그다음 이어서 실행한다.

```bash
git clone git@github-backend:BootCampFinal/Backend.git ~/backend
git clone git@github-frontend:BootCampFinal/Frontend.git ~/frontend
git -C ~/backend switch main
git -C ~/frontend switch main
exit
```

## 5. DB 만들기

```bash
sudo mysql
```

```sql
CREATE DATABASE mijeong CHARACTER SET utf8mb4;
CREATE USER 'mijeong'@'localhost' IDENTIFIED BY '여기에_긴_비밀번호';
GRANT ALL PRIVILEGES ON mijeong.* TO 'mijeong'@'localhost';
EXIT;
```

비밀번호는 영문과 숫자로만 길게 만든다. 테이블은 Backend가 켜질 때 만든다.

## 6. 환경변수

```bash
sudo mkdir -p /etc/mijeong
sudo cp /home/mijeong/backend/deploy/backend.env.example /etc/mijeong/backend.env
sudo chmod 600 /etc/mijeong/backend.env
sudo nano /etc/mijeong/backend.env
```

`SPRING_DATASOURCE_PASSWORD`와 `FRONTEND_ORIGINS`를 채운다. 소셜 로그인 키는 나중에 넣어도 된다.

지도 키는 Frontend를 **빌드할 때** 코드에 들어가므로 빌드 전에 만든다. 지도가 아직 필요 없으면 건너뛴다.

```bash
sudo -u mijeong nano /home/mijeong/frontend/.env.local
```

```
NEXT_PUBLIC_KAKAO_MAP_KEY=카카오_JavaScript_키
```

## 7. 빌드하고 켜기

```bash
sudo -iu mijeong bash -c 'cd ~/backend && ./gradlew bootJar && cp build/libs/backend-0.0.1-SNAPSHOT.jar ~/app/backend.jar'
sudo -iu mijeong bash -c 'cd ~/frontend && npm ci && npm run build'

sudo cp /home/mijeong/backend/deploy/*.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now mijeong-backend mijeong-frontend
```

`enable`이 되어 있어 서버를 껐다 켜도 저절로 켜진다. 상태와 로그:

```bash
systemctl status mijeong-backend mijeong-frontend
journalctl -u mijeong-backend -n 100 --no-pager
```

Backend를 처음 켜면 테이블을 만들고 제주 장소 자료를 채운다. 로그에 「비어 있던 장소 자료를 채웠습니다」가 나온다.

## 8. Nginx와 HTTPS

```bash
sudo cp /home/mijeong/backend/deploy/nginx.conf /etc/nginx/sites-available/mijeong
sudo sed -i 's/example.com/내도메인/' /etc/nginx/sites-available/mijeong
sudo ln -s /etc/nginx/sites-available/mijeong /etc/nginx/sites-enabled/mijeong
sudo rm /etc/nginx/sites-enabled/default
sudo nginx -t && sudo systemctl reload nginx
sudo certbot --nginx -d 내도메인
```

certbot이 물으면 이메일을 넣고, HTTP를 HTTPS로 넘기는 쪽을 고른다. 인증서는 자동으로 갱신된다. 확인: `sudo certbot renew --dry-run`

> certbot은 `/etc/nginx/sites-available/mijeong`에 HTTPS 설정을 덧붙인다. 나중에 `nginx.conf`를 다시 복사하면 그 설정이 지워지므로, 복사한 뒤에는 `sudo certbot --nginx -d 내도메인`을 다시 실행한다.

## 9. 소셜 로그인과 지도

| 어디에 | 무엇을 |
|---|---|
| 카카오 개발자 → Redirect URI | `https://내도메인/login/oauth2/code/kakao` |
| 구글 클라우드 → 승인된 리디렉션 URI | `https://내도메인/login/oauth2/code/google` |
| 카카오 개발자 → JavaScript SDK 도메인 | `https://내도메인` |

키를 `/etc/mijeong/backend.env`에 넣고 `sudo systemctl restart mijeong-backend`를 실행한다.

## 확인할 것

- [ ] `https://내도메인`에서 첫 화면이 열린다
- [ ] `https://내도메인/api/rooms`가 401로 답한다 (Backend까지 이어짐)
- [ ] `https://내도메인/v3/api-docs`가 열리지 않는다
- [ ] 내 PC에서 `탄력적IP:3306`, `:8080`, `:3000`에 접속되지 않는다
- [ ] 가입, 로그인 후 브라우저를 닫았다 열어도 로그인이 유지된다
- [ ] 두 브라우저에서 같은 회의실을 열면 변경이 1초 안에 보인다
- [ ] 아무것도 안 하고 5분이 지나도 연결이 유지된다
- [ ] `sudo reboot` 뒤에 모두 저절로 켜진다

---

## 새 버전 올리기

코드만 바뀌었을 때는 AWS 콘솔에서 할 일이 없다. 서버에 접속해 아래를 실행한다. Backend가 다시 켜지는 1분쯤 서비스가 멈춘다. 로그인은 유지된다.

1. `develop` → `main` PR을 머지한다.
2. **백업**한다 (아래 「백업과 되돌리기」).
3. 지금 버전을 적어 둔다.

   ```bash
   sudo -u mijeong git -C /home/mijeong/backend rev-parse --short HEAD
   sudo -u mijeong git -C /home/mijeong/frontend rev-parse --short HEAD
   ```

4. Backend

   ```bash
   sudo -iu mijeong bash -c 'cd ~/backend && git pull --ff-only && cp ~/app/backend.jar ~/app/backend.jar.previous && ./gradlew bootJar && cp build/libs/backend-0.0.1-SNAPSHOT.jar ~/app/backend.jar'
   sudo systemctl restart mijeong-backend
   ```

5. Frontend

   ```bash
   sudo systemctl stop mijeong-frontend
   sudo -iu mijeong bash -c 'cd ~/frontend && git pull --ff-only && npm ci && npm run build'
   sudo systemctl start mijeong-frontend
   ```

6. 위 「확인할 것」의 앞 세 가지와 로그인을 확인한다.

`deploy/`의 파일이 바뀐 버전이면 그 파일을 다시 복사한다. 서비스 파일은 `daemon-reload` 뒤 재시작하고, `nginx.conf`는 8번의 주의를 따른다. 새 환경변수가 생겼으면 `/etc/mijeong/backend.env`에 더한다.

## 백업과 되돌리기

DB가 서버 안에 있어 **자동 백업이 없다.** 배포 전과 시연 전에 백업한다.

```bash
mkdir -p ~/backup && chmod 700 ~/backup
sudo mysqldump --single-transaction --databases mijeong | gzip > ~/backup/mijeong-$(date +%F-%H%M).sql.gz
```

서버가 통째로 망가지는 것에 대비해 AWS의 EC2 → 볼륨 → **스냅샷 생성**도 해 둔다. 백업 파일에는 회원 정보가 있으므로 공유하지 않는다.

**Backend 되돌리기** (앞의 jar로)

```bash
sudo -u mijeong cp /home/mijeong/app/backend.jar.previous /home/mijeong/app/backend.jar
sudo systemctl restart mijeong-backend
```

마이그레이션은 더하기만 하므로 보통 DB는 되돌리지 않아도 앞 버전이 켜진다.

**Frontend 되돌리기** (3번에서 적어 둔 버전으로)

```bash
sudo systemctl stop mijeong-frontend
sudo -iu mijeong bash -c 'cd ~/frontend && git switch --detach 적어둔버전 && npm ci && npm run build'
sudo systemctl start mijeong-frontend
```

다음에 올릴 때는 먼저 `git switch main`을 한다.

**DB 되돌리기** (자료가 망가졌을 때만. 백업 뒤에 쓴 내용은 사라진다)

```bash
sudo systemctl stop mijeong-backend
sudo mysql -e "DROP DATABASE mijeong"
gunzip -c ~/backup/파일이름.sql.gz | sudo mysql
sudo systemctl start mijeong-backend
```

## 장소 자료 새것으로 바꾸기

서버를 켤 때의 자동 채우기는 **비어 있을 때만** 한다. 새 자료는 직접 넣어야 한다. 상가정보는 분기마다 새로 나오므로 그때, 관광지는 시연 전처럼 필요할 때 바꾼다. 먼저 백업한다. 서비스는 끄지 않아도 된다.

**상가정보:** 공공데이터포털의 「소상공인시장진흥공단_상가(상권)정보」를 받아 압축을 풀고 제주 CSV만 서버에 올린다. 내 PC에서:

```powershell
scp -i "C:\키 있는 곳\키.pem" "C:\받은 곳\제주.csv" ubuntu@탄력적IP:/tmp/jeju-store.csv
```

서버에서:

```bash
sudo systemd-run --wait --pipe -p User=mijeong -p EnvironmentFile=/etc/mijeong/backend.env /usr/bin/java -jar /home/mijeong/app/backend.jar --spring.profiles.active=import --import.source=STORE --import.file=/tmp/jeju-store.csv
rm /tmp/jeju-store.csv
```

**관광지:** 인증키를 잠깐 파일에 두고 끝나면 지운다.

```bash
sudo install -m 600 /dev/null /etc/mijeong/tour.env
sudo nano /etc/mijeong/tour.env     # TOUR_API_KEY=인증키(Decoding)
sudo systemd-run --wait --pipe -p User=mijeong -p EnvironmentFile=/etc/mijeong/backend.env -p EnvironmentFile=/etc/mijeong/tour.env /usr/bin/java -jar /home/mijeong/app/backend.jar --spring.profiles.active=import --import.source=TOUR
sudo rm /etc/mijeong/tour.env
```

「자료를 넣었습니다」가 나오면 끝이다. 새 자료에 없는 곳은 영업하지 않는 곳으로 바뀌므로 받은 파일을 줄이지 않는다.

---

## 나중에 AWS를 바꿔야 할 때

| 상황 | AWS에서 하는 일 | 서버와 코드에서 할 일 |
|---|---|---|
| 새 기능, 버그 수정 | 없음 | 「새 버전 올리기」 |
| 느리거나 메모리 부족 | 인스턴스 유형 올리기 | 없음 |
| 디스크 부족 | 볼륨 크기 늘리기 | 파일 시스템 늘리기 |
| 도메인 바꾸기 | DNS A 레코드 | 아래 참고 |
| DB를 따로 두기 | RDS 만들기 | 자료 옮기고 주소 바꾸기 |
| 서버를 두 대 이상 | 로드 밸런서 | **코드를 먼저 바꿔야 한다** |

**먼저 무엇이 모자란지 본다.** `free -h`(메모리), `df -h`(디스크), EC2 모니터링 탭(CPU).

**인스턴스 유형 올리기** (몇 분 멈춤)
1. 스냅샷을 만든다.
2. 인스턴스 **중지** (종료가 아니다. 종료하면 서버가 지워진다).
3. 작업 → 인스턴스 설정 → 인스턴스 유형 변경 → 예: `t3.large`
4. 시작. 탄력적 IP라서 주소는 그대로다.
5. 메모리를 늘렸으면 `mijeong-backend.service`의 `-Xmx`도 올릴지 본다.

**디스크 늘리기** (멈추지 않음)
1. EC2 → 볼륨 → 볼륨 수정 → 크기. 줄일 수는 없다.
2. 서버에서 `lsblk`로 이름을 확인한 뒤:

   ```bash
   sudo growpart /dev/nvme0n1 1
   sudo resize2fs /dev/nvme0n1p1
   ```

**도메인 바꾸기**
1. 새 도메인의 A 레코드를 탄력적 IP로.
2. Nginx의 `server_name`을 바꾸고 `sudo certbot --nginx -d 새도메인`.
3. `FRONTEND_ORIGINS`를 바꾸고 Backend 재시작.
4. 카카오·구글의 Redirect URI와 지도 도메인에 새 주소를 등록.

**DB를 RDS로 옮기기**
1. RDS MySQL을 같은 VPC에 만든다. 퍼블릭 액세스는 끈다. 3306은 EC2의 보안 그룹에서만 연다. 버전을 고를 때 지원 기간과 추가 요금을 확인하고, 8.0이 아닌 버전이면 먼저 개발 PC에서 테스트를 돌린다.
2. Backend를 멈추고 백업한 뒤 RDS에 넣는다.
3. `SPRING_DATASOURCE_URL`, `USERNAME`, `PASSWORD`를 RDS 것으로 바꾸고 켠다.
4. 확인이 끝나면 EC2의 MySQL을 끈다.

**서버를 두 대 이상으로** — 지금 코드는 WebSocket 연결과 접속자 목록을 서버 메모리에 둔다. 서버를 나누면 다른 서버에 붙은 사람에게 변경이 알려지지 않는다. 서버 사이에 알림을 전하는 구조를 먼저 만들어야 한다.

**쓰지 않을 때** — 인스턴스를 중지하면 서버 요금은 멈추지만 디스크와 탄력적 IP 요금은 계속 나온다. 완전히 끝낼 때는 백업을 받은 뒤 인스턴스 종료, 볼륨과 스냅샷 삭제, 탄력적 IP 반납을 한다.

**한 달에 한 번** — `sudo apt update && sudo apt upgrade -y`로 보안 업데이트를 하고, Billing에서 요금을 확인한다.

## 막혔을 때

| 증상 | 볼 것 |
|---|---|
| 502 Bad Gateway | `systemctl status`로 Backend, Frontend가 켜졌는지 |
| Backend가 바로 꺼짐 | `journalctl -u mijeong-backend`. DB 비밀번호와 환경변수 |
| 변경이 바로 안 보임 | `FRONTEND_ORIGINS`가 주소창의 주소와 똑같은지 (`https://` 포함, 끝에 `/` 없음) |
| 소셜 로그인 오류 | Redirect URI가 정확한지, `SERVER_FORWARD_HEADERS_STRATEGY=framework`가 있는지 |
| 지도가 안 뜸 | 키를 넣고 **다시 빌드**했는지, 도메인을 등록했는지 |
| 빌드가 멈춤 | `free -h`로 스왑이 켜졌는지 |

`www` 없이 쓰는 주소와 `www` 주소를 모두 열려면 두 주소를 `server_name`, certbot, `FRONTEND_ORIGINS`에 함께 넣는다. 로그인 쿠키가 주소마다 따로이므로 처음에는 하나만 쓰는 것이 좋다.

## 주의

- 장소 검색 주소에는 현재 위치(`latitude`, `longitude`)가 들어간다. `nginx.conf`는 접속 기록에서 `?` 뒤를 빼고, 오류 기록은 심각한 것만 남긴다. 이 두 줄을 지우지 않는다.
- 서비스를 팀 밖에 열기 전에 장소 자료 두 가지의 이용 조건을 확인한다.
