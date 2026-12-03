package vn.edu.iuh.fit.thunderfood.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import vn.edu.iuh.fit.thunderfood.entity.ReviewReplyEntity;

public interface ReviewReplyRepository extends JpaRepository<ReviewReplyEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ReviewReplyEntity> findWithLockByReviewId(Long reviewId);
}
