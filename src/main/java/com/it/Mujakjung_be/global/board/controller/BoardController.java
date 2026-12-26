package com.it.Mujakjung_be.global.board.controller;
import com.it.Mujakjung_be.global.board.dto.BoardDto;
import com.it.Mujakjung_be.global.board.service.BoardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.io.IOException;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/board")
public class BoardController {
    private final BoardService service;

    @PostMapping("/save")
    // @RequestParam 대신 @ModelAttribute를 사용해야 formData를 객체로 받을 수 있어!
    public ResponseEntity<BoardDto> save(@ModelAttribute BoardDto dto, Authentication authentication) throws IOException {
        String email = authentication.getName();
        return ResponseEntity.ok(service.write(dto, email));
    }

    @GetMapping("/list")
    public ResponseEntity<List<BoardDto>> list(){
        return ResponseEntity.ok(service.findAll());
    }
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<BoardDto> delete(@PathVariable Long id , Authentication au) {
        String email  = au.getName();
        service.delete(id , email);
        return ResponseEntity.ok().build();
    }
    @GetMapping("/{id}")
    public ResponseEntity<BoardDto> detail(@PathVariable Long id){
        return ResponseEntity.ok(service.findById(id));
    }
    @PutMapping("/{id}")
    public Long update(@PathVariable Long id , @RequestBody BoardDto dto , Authentication authentication) {
        String email = authentication.getName();
        return service.update(id, dto, email);
    }
}
