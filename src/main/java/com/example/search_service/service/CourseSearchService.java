package com.example.search_service.service;

import com.example.search_service.document.CourseDocument;
import com.example.search_service.meili.MeilisearchClient;
import com.example.search_service.meili.MeilisearchException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class CourseSearchService {

    static final int SEARCH_LIMIT = 100;
    static final int PAGE_SIZE = 1000;

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");

    private final MeilisearchClient meili;

    /**
     * Index (upsert) một môn. {@code id} suy ra từ {@code courseName|subtopic} (UUID theo tên),
     * nên index lại cùng môn chỉ ghi đè, không tạo bản trùng.
     */
    public CourseDocument indexCourse(CourseDocument course) {
        String courseName = course.getCourseName() != null ? course.getCourseName().trim() : "";
        String subtopic = normalizeSubtopic(course.getSubtopic());

        CourseDocument doc = new CourseDocument(
                courseId(courseName, subtopic),
                courseName,
                subtopic,
                buildSearchText(courseName, subtopic));
        meili.addDocuments(List.of(doc));
        return doc;
    }

    public List<CourseDocument> searchByCourseName(String courseName) {
        return meili.search(courseName, List.of("courseName"), SEARCH_LIMIT);
    }

    public List<CourseDocument> searchBySubtopic(String subtopic) {
        return meili.search(subtopic, List.of("subtopic"), SEARCH_LIMIT);
    }

    public List<CourseDocument> searchByText(String searchText) {
        return meili.search(searchText, null, SEARCH_LIMIT);
    }

    public List<CourseDocument> getAllCourses() {
        List<CourseDocument> result = new ArrayList<>();
        int offset = 0;
        while (true) {
            MeilisearchClient.DocumentsPage page = meili.getDocuments(offset, PAGE_SIZE);
            List<CourseDocument> batch = page == null || page.results() == null ? List.of() : page.results();
            result.addAll(batch);
            offset += batch.size();
            if (batch.isEmpty() || offset >= page.total()) {
                return result;
            }
        }
    }

    /** Xoá mọi môn và CHỜ task xong: User Service gọi clear rồi index lại ngay. */
    public void clearAllCourses() {
        MeilisearchClient.Task task = meili.waitForTask(meili.deleteAllDocuments().taskUid());
        // Index chưa tồn tại thì cũng là "đã rỗng"
        if (!task.isSucceeded() && !"index_not_found".equals(task.errorCode())) {
            throw new MeilisearchException("Xoá dữ liệu Meilisearch thất bại: " + task.error());
        }
    }

    // ---------- helpers ----------

    /** Subtopic null/trống/"null" → chuỗi rỗng (như trước). */
    static String normalizeSubtopic(String subtopic) {
        if (subtopic == null) {
            return "";
        }
        String s = subtopic.trim();
        return "null".equalsIgnoreCase(s) ? "" : s;
    }

    static String courseId(String courseName, String subtopic) {
        return UUID.nameUUIDFromBytes((courseName + "|" + subtopic).getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** "courseName subtopic" + bản bỏ dấu (nếu khác), để truy vấn không dấu vẫn khớp. */
    static String buildSearchText(String courseName, String subtopic) {
        String text = subtopic.isEmpty() ? courseName : courseName + " " + subtopic;
        text = text.trim();
        String folded = foldDiacritics(text);
        return folded.equals(text) ? text : text + " " + folded;
    }

    static String foldDiacritics(String s) {
        String noMarks = COMBINING_MARKS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
        return Normalizer.normalize(noMarks.replace('đ', 'd').replace('Đ', 'D'), Normalizer.Form.NFC);
    }
}
