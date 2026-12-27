package com.itguangtou.controller;

import com.itguangtou.demo.DemoDirectory;
import com.itguangtou.demo.DemoDirectory.*;
import com.itguangtou.handler.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("demo & dev & !prod")
@RequestMapping("/demo")
@RequiredArgsConstructor
public class DemoController {
    private final DemoDirectory directory;
    public record Switch(String role) {}
    public record Reset(Integer version) {}

    private static String token(String header){
        return header!=null && header.startsWith("Bearer ")?header.substring(7):"";
    }
    @PostMapping("/login")
    public Result<Ticket> login(@RequestBody Login login){return Result.ok(directory.login(login));}

    @GetMapping("/session")
    public Result<Ticket> session(@RequestHeader("Authorization") String header){return Result.ok(directory.current(token(header)));}

    @PostMapping("/switch")
    public Result<Ticket> change(@RequestHeader("Authorization") String header,@RequestBody Switch body){
        return Result.ok(directory.change(token(header),body.role()));
    }
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader("Authorization") String header){
        directory.exit(token(header));return Result.ok();
    }
    @GetMapping("/batches")
    public Result<?> list(@RequestHeader("Authorization") String header){return Result.ok(directory.list(token(header)));}

    @PostMapping("/accounts")
    public Result<Credential> issue(@RequestHeader("Authorization") String header,@RequestBody Issue request) throws Exception {
        return Result.ok(directory.issue(token(header),request));
    }
    @PostMapping("/accounts/{name}/{action}")
    public Result<Credential> manage(@RequestHeader("Authorization") String header,@PathVariable String name,@PathVariable String action){
        return Result.ok(directory.manage(token(header),name,action));
    }
    @PostMapping("/batches/{id}/reset")
    public Result<Impact> reset(@RequestHeader("Authorization") String header,@PathVariable String id,@RequestBody Reset body) throws Exception {
        return Result.ok(directory.reset(token(header),id,body.version()));
    }
}
