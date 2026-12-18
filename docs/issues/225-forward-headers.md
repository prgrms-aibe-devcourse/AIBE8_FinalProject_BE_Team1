# #225 nginx 뒤 배포 서버에서 구글 로그인 redirect URI가 http로 만들어진다

- 이슈: #225 · 담당: 영서 · 작성일: 2026-12-18

## 한 줄 요약

배포 서버(prod)가 nginx가 알려 준 원래 주소(`https://<도메인>`)를 믿게 해서, 구글 로그인 redirect URI가 https로 만들어진다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 설정 | `application-prod.yml` — `server.forward-headers-strategy: native` |

## 흐름

```
브라우저 ──https://<도메인>/oauth2/authorization/google──▶ nginx (HTTPS를 여기서 끝냄)
nginx ──http://<백엔드 사설 IP>:8080 + X-Forwarded-Proto: https, Host: <도메인>──▶ Spring
Spring: 원래 요청은 https://<도메인> 이었구나
  → 구글로 302, redirect_uri=https://<도메인>/login/oauth2/code/google
```

- 설정이 없으면 Spring은 자기가 받은 그대로 `http`로 만든다. 구글 콘솔에 등록한 `https://...`와 달라서 구글이 `redirect_uri_mismatch`로 막는다.

## 확인한 결과

jar를 `prod` 프로필로 켜고 nginx처럼 헤더를 붙여 `GET /oauth2/authorization/google`을 보냈다 (`Host: teum.example`, `X-Forwarded-Proto: https`).

| 상황 | 구글로 보내는 redirect_uri |
| --- | --- |
| 이번 설정 | `https://teum.example/login/oauth2/code/google` |
| 설정 없음 (예전) | `http://teum.example/login/oauth2/code/google` |

## 헷갈리기 쉬운 것

- `native`는 Tomcat이 `X-Forwarded-*` 헤더를 읽는 방식이다. 아무나 보낸 헤더를 믿지 않고, 사설 IP(10.x, 172.16~31.x, 192.168.x, 127.x)에서 온 요청의 헤더만 믿는다. nginx는 같은 VPC의 사설 IP(172.31.x)라서 믿는다.
- nginx 설정에 `proxy_set_header Host $host;`와 `proxy_set_header X-Forwarded-Proto $scheme;`가 있어야 한다.
- local 프로필에는 넣지 않았다. 내 컴퓨터에서는 nginx 없이 바로 8080을 부른다.

## 한계·다음 이슈

- 구글 콘솔 OAuth 클라이언트에 `https://<도메인>/login/oauth2/code/google`을 등록하는 일은 콘솔에서 따로 한다.
