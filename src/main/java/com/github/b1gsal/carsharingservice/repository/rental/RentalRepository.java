package com.github.b1gsal.carsharingservice.repository.rental;

import com.github.b1gsal.carsharingservice.model.Rental;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Listing and lookup queries deliberately avoid fetching car/user: those associations are
 * soft-deletable (@SQLRestriction), and a fetch join would silently drop rentals whose car or
 * user was deleted. The response DTO only needs their ids, which lazy proxies provide.
 */
public interface RentalRepository extends JpaRepository<Rental, Long> {
    boolean existsByUserIdAndActualReturnDateIsNull(Long userId);

    boolean existsByCarIdAndActualReturnDateIsNull(Long carId);

    Page<Rental> findByUserIdAndActualReturnDateIsNotNull(Long userId, Pageable pageable);

    Page<Rental> findByUserIdAndActualReturnDateIsNull(Long userId, Pageable pageable);

    Page<Rental> findByUserId(Long actualUserId, Pageable pageable);

    Page<Rental> findByActualReturnDateIsNull(Pageable pageable);

    Page<Rental> findByActualReturnDateIsNotNull(Pageable pageable);

    Optional<Rental> findByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = {"car", "user"})
    List<Rental> findByActualReturnDateIsNullAndReturnDateLessThanEqual(LocalDate date);
}
