package com.adbs.reljoin.controller;

import com.adbs.reljoin.service.DataGeneratorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/data")
public class DataGenerationController {

    @Autowired
    private DataGeneratorService service;

    @PostMapping("/generate")
    public String generate(@RequestParam(defaultValue = "100") int customers) {
        service.generate(customers);
        return "Generated " + customers + " customers with related data!";
    }
}
