package nz.kiwitill.web;

import jakarta.validation.Valid;
import nz.kiwitill.dto.Dtos.NewMember;
import nz.kiwitill.model.Member;
import nz.kiwitill.service.MemberService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService members;

    public MemberController(MemberService members) {
        this.members = members;
    }

    @GetMapping
    public List<Member> search(@RequestParam(required = false) String q) {
        return members.search(q);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Member signUp(@Valid @RequestBody NewMember request) {
        return members.signUp(request);
    }
}
