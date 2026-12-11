package nz.kiwitill.service;

import nz.kiwitill.dto.Dtos.NewMember;
import nz.kiwitill.model.Member;
import nz.kiwitill.repo.MemberRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class MemberService {

    private final MemberRepository members;

    public MemberService(MemberRepository members) {
        this.members = members;
    }

    @Transactional(readOnly = true)
    public List<Member> search(String q) {
        return q == null || q.isBlank() ? members.findAll() : members.search(q.trim());
    }

    public Member signUp(NewMember req) {
        members.findByPhone(req.phone()).ifPresent(m -> {
            throw new PosException(HttpStatus.CONFLICT, "A member with phone " + req.phone() + " already exists");
        });
        return members.save(new Member(req.name().trim(), req.phone(), req.email()));
    }
}
