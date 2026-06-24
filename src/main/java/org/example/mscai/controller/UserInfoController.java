package org.example.mscai.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/user")
public class UserInfoController {

    @GetMapping("/info")
    public Map<String, Object> info(@AuthenticationPrincipal UserDetails userDetails) {
        Map<String, Object> body = new HashMap<>();
        body.put("username", userDetails.getUsername());
        body.put("roles", userDetails.getAuthorities().stream().map(Object::toString).toList());
        body.put("message", "Token 有效,已通过认证");
        return body;
    }
}
