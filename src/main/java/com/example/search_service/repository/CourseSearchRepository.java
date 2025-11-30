package com.example.search_service.repository;

import com.example.search_service.document.CourseDocument;
import org.springframework.data.elasticsearch.annotations.Query;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface CourseSearchRepository extends ElasticsearchRepository<CourseDocument, String> {
    List<CourseDocument> findByCourseNameContainingIgnoreCase(String courseName);
    List<CourseDocument> findBySubtopicContainingIgnoreCase(String subtopic);
    
    @Query("{\"bool\": {\"should\": [{\"wildcard\": {\"searchText\": \"*?0*\"}}, {\"match\": {\"searchText\": {\"query\": \"?0\", \"fuzziness\": \"AUTO\"}}}]}}")
    List<CourseDocument> findBySearchTextContainingIgnoreCase(String searchText);
    
    Optional<CourseDocument> findByCourseNameAndSubtopic(String courseName, String subtopic);
}
