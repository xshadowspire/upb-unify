package com.upbunify.controller;

import com.upbunify.dto.ApiResponse;
import com.upbunify.dto.FilterDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.service.FilterService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class FilterController {
    @Autowired
    private FilterService filterService;
    private static final Logger LOGGER = LoggerFactory.getLogger(FilterController.class);

    @GetMapping("/filters")
    public ResponseEntity<ApiResponse<List<FilterDto>>> getFilters(){
        LOGGER.info("GET /filters request received");
        List<FilterDto> filters = filterService.getAllFilters();
        return ResponseEntity.ok(ApiResponse.success(filters));
    }
}
