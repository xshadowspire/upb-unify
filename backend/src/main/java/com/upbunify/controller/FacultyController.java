package com.upbunify.controller;

import com.upbunify.dto.FacultyDto;
import com.upbunify.service.FacultyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class FacultyController {

    private final FacultyService facultyService;

    // Public: pagina de înregistrare arată facultatea dedusă din email înainte de trimitere.
    @GetMapping("/faculties")
    public ResponseEntity<List<FacultyDto>> getFaculties() {
        return ResponseEntity.ok(facultyService.list());
    }
}
