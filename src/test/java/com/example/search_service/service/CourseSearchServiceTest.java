package com.example.search_service.service;

import com.example.search_service.document.CourseDocument;
import com.example.search_service.meili.MeiliTestSupport;
import com.example.search_service.meili.MeilisearchException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class CourseSearchServiceTest {

    private static final String BASE = MeiliTestSupport.URL;

    private MeiliTestSupport m;
    private CourseSearchService service;

    @BeforeEach
    void setUp() {
        m = new MeiliTestSupport();
        service = new CourseSearchService(m.client);
    }

    private static String expectedId(String name, String subtopic) {
        return UUID.nameUUIDFromBytes((name + "|" + subtopic).getBytes(StandardCharsets.UTF_8)).toString();
    }

    @Test
    void indexUpsertsWithDeterministicIdAndFoldedSearchText() {
        String id = expectedId("Lập trình Java", "Đồ án");
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/documents?primaryKey=id"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + MeiliTestSupport.KEY))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].courseName").value("Lập trình Java"))
                .andExpect(jsonPath("$[0].subtopic").value("Đồ án"))
                .andExpect(jsonPath("$[0].searchText").value("Lập trình Java Đồ án Lap trinh Java Do an"))
                .andRespond(withStatus(HttpStatus.ACCEPTED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"taskUid\":7}"));

        CourseDocument doc = service.indexCourse(new CourseDocument("ignored", "Lập trình Java", "Đồ án", null));

        m.server.verify();
        assertThat(doc.getId()).isEqualTo(id);
        assertThat(doc.getSearchText()).isEqualTo("Lập trình Java Đồ án Lap trinh Java Do an");
    }

    @Test
    void sameCourseAlwaysGetsSameId() {
        CourseDocument a = new CourseDocument(null, "Cơ sở dữ liệu", null, null);
        CourseDocument b = new CourseDocument(null, "Cơ sở dữ liệu", "null", null);
        m.server.expect(org.springframework.test.web.client.ExpectedCount.times(2),
                        requestTo(BASE + "/indexes/courses/documents?primaryKey=id"))
                .andRespond(withStatus(HttpStatus.ACCEPTED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"taskUid\":1}"));

        String idA = service.indexCourse(a).getId();
        String idB = service.indexCourse(b).getId();

        assertThat(idA).isEqualTo(idB).isEqualTo(expectedId("Cơ sở dữ liệu", ""));
    }

    @Test
    void blankOrNullStringSubtopicIsDropped() {
        assertThat(CourseSearchService.normalizeSubtopic(null)).isEmpty();
        assertThat(CourseSearchService.normalizeSubtopic("  ")).isEmpty();
        assertThat(CourseSearchService.normalizeSubtopic("NULL")).isEmpty();
        assertThat(CourseSearchService.buildSearchText("Toán rời rạc", "")).isEqualTo("Toán rời rạc Toan roi rac");
        assertThat(CourseSearchService.buildSearchText("Java", "")).isEqualTo("Java");
    }

    @Test
    void foldsVietnameseDiacritics() {
        assertThat(CourseSearchService.foldDiacritics("Đại số tuyến tính – Ứng dụng"))
                .isEqualTo("Dai so tuyen tinh – Ung dung");
    }

    @Test
    void searchPostsQueryWithLimitAndReturnsHits() {
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/search"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"q\":\"lap trinh\",\"limit\":100}", true))
                .andRespond(withSuccess("""
                        {"hits":[{"id":"1","courseName":"Lập trình C","subtopic":"","searchText":"Lập trình C Lap trinh C"}],
                         "query":"lap trinh","processingTimeMs":1,"estimatedTotalHits":1}""", MediaType.APPLICATION_JSON));

        List<CourseDocument> hits = service.searchByText("lap trinh");

        m.server.verify();
        assertThat(hits).containsExactly(new CourseDocument("1", "Lập trình C", "", "Lập trình C Lap trinh C"));
    }

    @Test
    void searchByNameAndSubtopicRestrictAttributes() {
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/search"))
                .andExpect(content().json("{\"q\":\"java\",\"limit\":100,\"attributesToSearchOn\":[\"courseName\"]}", true))
                .andRespond(withSuccess("{\"hits\":[]}", MediaType.APPLICATION_JSON));
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/search"))
                .andExpect(content().json("{\"q\":\"do an\",\"limit\":100,\"attributesToSearchOn\":[\"subtopic\"]}", true))
                .andRespond(withSuccess("{\"hits\":[]}", MediaType.APPLICATION_JSON));

        assertThat(service.searchByCourseName("java")).isEmpty();
        assertThat(service.searchBySubtopic("do an")).isEmpty();
        m.server.verify();
    }

    @Test
    void searchOnMissingIndexReturnsEmpty() {
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/search"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"code\":\"index_not_found\"}"));

        assertThat(service.searchByText("java")).isEmpty();
    }

    @Test
    void getAllPagesThroughDocuments() {
        StringBuilder page1 = new StringBuilder("{\"results\":[");
        for (int i = 0; i < CourseSearchService.PAGE_SIZE; i++) {
            page1.append(i == 0 ? "" : ",").append("{\"id\":\"").append(i).append("\",\"courseName\":\"C").append(i).append("\"}");
        }
        page1.append("],\"offset\":0,\"limit\":1000,\"total\":1001}");
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/documents?offset=0&limit=1000"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(page1.toString(), MediaType.APPLICATION_JSON));
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/documents?offset=1000&limit=1000"))
                .andRespond(withSuccess("{\"results\":[{\"id\":\"last\",\"courseName\":\"Z\"}],\"offset\":1000,\"limit\":1000,\"total\":1001}",
                        MediaType.APPLICATION_JSON));

        List<CourseDocument> all = service.getAllCourses();

        m.server.verify();
        assertThat(all).hasSize(1001);
        assertThat(all.get(1000).getId()).isEqualTo("last");
    }

    @Test
    void clearDeletesAllDocumentsAndWaitsForTask() {
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/documents"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.ACCEPTED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"taskUid\":9,\"status\":\"enqueued\"}"));
        m.server.expect(once(), requestTo(BASE + "/tasks/9"))
                .andRespond(withSuccess("{\"uid\":9,\"status\":\"enqueued\"}", MediaType.APPLICATION_JSON));
        m.server.expect(once(), requestTo(BASE + "/tasks/9"))
                .andRespond(withSuccess("{\"uid\":9,\"status\":\"processing\"}", MediaType.APPLICATION_JSON));
        m.server.expect(once(), requestTo(BASE + "/tasks/9"))
                .andRespond(withSuccess("{\"uid\":9,\"status\":\"succeeded\"}", MediaType.APPLICATION_JSON));

        service.clearAllCourses();

        m.server.verify();
    }

    @Test
    void clearOnMissingIndexIsOk() {
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/documents"))
                .andRespond(withStatus(HttpStatus.ACCEPTED).contentType(MediaType.APPLICATION_JSON).body("{\"taskUid\":4}"));
        m.server.expect(once(), requestTo(BASE + "/tasks/4"))
                .andRespond(withSuccess("{\"uid\":4,\"status\":\"failed\",\"error\":{\"code\":\"index_not_found\"}}",
                        MediaType.APPLICATION_JSON));

        service.clearAllCourses();
        m.server.verify();
    }

    @Test
    void clearFailsWhenTaskFails() {
        m.server.expect(once(), requestTo(BASE + "/indexes/courses/documents"))
                .andRespond(withStatus(HttpStatus.ACCEPTED).contentType(MediaType.APPLICATION_JSON).body("{\"taskUid\":4}"));
        m.server.expect(once(), requestTo(BASE + "/tasks/4"))
                .andRespond(withSuccess("{\"uid\":4,\"status\":\"failed\",\"error\":{\"code\":\"internal\"}}",
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.clearAllCourses()).isInstanceOf(MeilisearchException.class);
    }
}
