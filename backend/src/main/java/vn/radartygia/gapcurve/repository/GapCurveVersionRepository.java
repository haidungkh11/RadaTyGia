package vn.radartygia.gapcurve.repository;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.radartygia.gapcurve.entity.GapCurveVersion;

public interface GapCurveVersionRepository extends JpaRepository<GapCurveVersion, Long> {

    /** Effective version = latest by data date, then by id (same-day re-publications). */
    @EntityGraph(attributePaths = "points")
    Optional<GapCurveVersion> findFirstByOrderByDataDateDescIdDesc();

    @EntityGraph(attributePaths = "points")
    @Query("select v from GapCurveVersion v where v.id = :id")
    Optional<GapCurveVersion> findWithPoints(@Param("id") Long id);

    /**
     * The version published just before (date, id): {@code dataDate < date OR (dataDate = date AND id < id)},
     * newest first. Use {@link #findPrevious(GapCurveVersion)}.
     */
    @EntityGraph(attributePaths = "points")
    Optional<GapCurveVersion> findFirstByDataDateLessThanOrDataDateAndIdLessThanOrderByDataDateDescIdDesc(
            LocalDate date, LocalDate sameDate, Long id);

    default Optional<GapCurveVersion> findPrevious(GapCurveVersion current) {
        return findFirstByDataDateLessThanOrDataDateAndIdLessThanOrderByDataDateDescIdDesc(
                current.getDataDate(), current.getDataDate(), current.getId());
    }

    Page<GapCurveVersion> findAllByOrderByDataDateDescIdDesc(Pageable pageable);
}
