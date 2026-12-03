package com.example.search_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Context lên được mà không cần Meilisearch chạy (tắt bước cấu hình index lúc khởi động). */
@SpringBootTest(properties = "meili.init.enabled=false")
class SearchServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
