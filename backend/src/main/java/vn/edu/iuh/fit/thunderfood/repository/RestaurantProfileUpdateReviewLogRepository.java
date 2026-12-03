package vn.edu.iuh.fit.thunderfood.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.iuh.fit.thunderfood.entity.RestaurantProfileUpdateReviewLogEntity;

public interface RestaurantProfileUpdateReviewLogRepository
        extends JpaRepository<RestaurantProfileUpdateReviewLogEntity, Long> {}
