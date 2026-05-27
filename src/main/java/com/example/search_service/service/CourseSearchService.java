package com.example.search_service.service;

import com.example.search_service.document.CourseDocument;
import com.example.search_service.repository.CourseSearchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CourseSearchService {

    private final CourseSearchRepository courseSearchRepository;

    public CourseDocument indexCourse(CourseDocument course) {
        // Check if course with same courseName and subtopic already exists
        String courseName = course.getCourseName();
        String subtopic = course.getSubtopic() != null ? course.getSubtopic() : "";
        
        var existingCourse = courseSearchRepository.findByCourseNameAndSubtopic(courseName, subtopic);
        if (existingCourse.isPresent()) {
            // Course already exists, return the existing one without indexing
            return existingCourse.get();
        }
        
        if (course.getId() == null) {
            course.setId(UUID.randomUUID().toString());
        }
        
        // Create searchText combining courseName and subtopic
        // Don't include "null" string in searchText
        String searchText = courseName != null ? courseName : "";
        if (subtopic != null && !subtopic.isEmpty() && !"null".equalsIgnoreCase(subtopic)) {
            searchText += " " + subtopic;
        }
        course.setSearchText(searchText.trim());
        
        return courseSearchRepository.save(course);
    }

    public List<CourseDocument> searchByCourseName(String courseName) {
        return courseSearchRepository.findByCourseNameContainingIgnoreCase(courseName);
    }

    public List<CourseDocument> searchBySubtopic(String subtopic) {
        return courseSearchRepository.findBySubtopicContainingIgnoreCase(subtopic);
    }

    public List<CourseDocument> searchByText(String searchText) {
        return courseSearchRepository.findBySearchTextContainingIgnoreCase(searchText);
    }

    public List<CourseDocument> getAllCourses() {
        List<CourseDocument> result = new ArrayList<>();
        courseSearchRepository.findAll().forEach(result::add);
        return result;
    }
    
    public void clearAllCourses() {
        courseSearchRepository.deleteAll();
    }
}
