package vn.edu.iuh.fit.thunderfood.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.iuh.fit.thunderfood.entity.ReviewImageEntity;

public interface ReviewImageRepository extends JpaRepository<ReviewImageEntity, Long> {

    Optional<ReviewImageEntity> findByIdAndReviewId(Long id, Long reviewId);

    @EntityGraph(attributePaths = {"review", "review.restaurant"})
    Optional<ReviewImageEntity> findWithReviewById(Long id);
}
