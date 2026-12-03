package vn.edu.iuh.fit.thunderfood.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.iuh.fit.thunderfood.entity.TagEntity;

public interface TagRepository extends JpaRepository<TagEntity, Integer> {

    List<TagEntity> findAllByOrderByTagTypeAscDisplayOrderAsc();
}
