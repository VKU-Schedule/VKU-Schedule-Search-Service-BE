# VKU Schedule – Search Service

Spring Boot 3.5 (Java 21) service tìm kiếm môn học, dùng **Meilisearch** (index `courses`) qua HTTP API
(`RestClient`, không dùng SDK). Cổng mặc định `8082`.

## Cấu hình

| Env | Property | Mặc định | Ghi chú |
|---|---|---|---|
| `MEILI_URL` | `meili.url` | `http://localhost:7700` | |
| `MEILI_MASTER_KEY` | `meili.master-key` | (trống) | gửi dạng `Authorization: Bearer <key>` |
| `MEILI_INIT_ENABLED` | `meili.init.enabled` | `true` | tạo index + searchableAttributes lúc khởi động |
| `MEILI_INIT_ATTEMPTS` | `meili.init.attempts` | `10` | số lần thử khi Meilisearch chưa sẵn sàng |
| `MEILI_INIT_RETRY_DELAY_MS` | `meili.init.retry-delay-ms` | `3000` | |

Lúc khởi động (thread nền, có thử lại nên app vẫn lên khi Meilisearch chưa sẵn sàng): tạo index `courses`
(primaryKey `id`) nếu chưa có, đặt `searchableAttributes = [courseName, subtopic, searchText]`.

## API (`/api/courses`)

Mọi kết quả có dạng `{id, courseName, subtopic, searchText}`.

| Method | Path | Ghi chú |
|---|---|---|
| `POST` | `/index` | body `{courseName, subtopic}`. `id` = UUID theo tên của `courseName\|subtopic` → index lại = ghi đè. `searchText` = tên + subtopic + bản bỏ dấu (tìm `lap trinh` ra `Lập trình`). Subtopic trống/`"null"` → `""`. |
| `GET` | `/search?query=` | tìm trên mọi trường, tối đa 100 kết quả |
| `GET` | `/search/by-name?courseName=` | chỉ `courseName` |
| `GET` | `/search/by-subtopic?subtopic=` | chỉ `subtopic` |
| `GET` | `/all` | tất cả (phân trang nội bộ) |
| `DELETE` | `/clear` | xoá mọi document và chờ task xong |

Chỉ `GET /api/courses/search**` đi qua API Gateway; `index` / `clear` / `all` do User Service gọi nội bộ
khi admin import danh mục môn học (clear rồi index từng môn).

## Chạy

```bash
docker run -d --rm --name meili -p 127.0.0.1:7700:7700 -e MEILI_MASTER_KEY=dev-master-key getmeili/meilisearch:v1.12.0
MEILI_MASTER_KEY=dev-master-key ./mvnw spring-boot:run
```

Test (không cần Meilisearch, dùng `MockRestServiceServer`):

```bash
./mvnw test
# hoặc không cần Java/Maven local:
docker run --rm -v "$PWD":/build -v vku-m2:/root/.m2 -w /build maven:3.9-eclipse-temurin-21 mvn -B test
```
