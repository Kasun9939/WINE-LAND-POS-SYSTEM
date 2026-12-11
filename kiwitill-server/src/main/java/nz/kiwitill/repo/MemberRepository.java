package nz.kiwitill.repo;

import nz.kiwitill.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByPhone(String phone);

    @Query("""
            select m from Member m
            where m.phone like concat('%', :q, '%')
               or lower(m.name) like lower(concat('%', :q, '%'))
            order by m.name
            """)
    List<Member> search(@Param("q") String q);
}
