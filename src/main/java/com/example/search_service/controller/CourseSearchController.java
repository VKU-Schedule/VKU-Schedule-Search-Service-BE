package com.example.search_service.controller;

import com.example.search_service.document.CourseDocument;
import com.example.search_service.service.CourseSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseSearchController {

    private final CourseSearchService courseSearchService;

    @PostMapping("/index")
    public ResponseEntity<CourseDocument> indexCourse(@RequestBody CourseDocument course) {
        CourseDocument indexed = courseSearchService.indexCourse(course);
        return ResponseEntity.ok(indexed);
    }

    @GetMapping("/search")
    public ResponseEntity<List<CourseDocument>> search(@RequestParam String query) {
        List<CourseDocument> results = courseSearchService.searchByText(query);
        return ResponseEntity.ok(results);
    }

    @GetMapping("/search/by-name")
    public ResponseEntity<List<CourseDocument>> searchByName(@RequestParam String courseName) {
        List<CourseDocument> results = courseSearchService.searchByCourseName(courseName);
        return ResponseEntity.ok(results);
    }

    @GetMapping("/search/by-subtopic")
    public ResponseEntity<List<CourseDocument>> searchBySubtopic(@RequestParam String subtopic) {
        List<CourseDocument> results = courseSearchService.searchBySubtopic(subtopic);
        return ResponseEntity.ok(results);
    }

    @GetMapping("/all")
    public ResponseEntity<List<CourseDocument>> getAllCourses() {
        List<CourseDocument> results = courseSearchService.getAllCourses();
        return ResponseEntity.ok(results);
    }
    
    @DeleteMapping("/clear")
    public ResponseEntity<String> clearAllCourses() {
        courseSearchService.clearAllCourses();
        return ResponseEntity.ok("All courses cleared from Elasticsearch");
    }
}
