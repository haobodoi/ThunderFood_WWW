package vn.edu.iuh.fit.thunderfood.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.iuh.fit.thunderfood.entity.OpeningHourEntity;

public interface OpeningHourRepository extends JpaRepository<OpeningHourEntity, Long> {

    List<OpeningHourEntity> findByRestaurantIdAndDayOfWeek(Long restaurantId, Integer dayOfWeek);

    List<OpeningHourEntity> findByRestaurantIdInAndDayOfWeek(Collection<Long> restaurantIds, Integer dayOfWeek);
}
