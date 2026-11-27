package vn.radartygia.gapcurve.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.radartygia.gapcurve.entity.GapCurvePoint;

public interface GapCurvePointRepository extends JpaRepository<GapCurvePoint, Long> {

    /**
     * One point per data date in [from, to] for a tenor: the point of the last version published on that date
     * (highest id), oldest date first. Same "latest by (data_date, id)" rule as the effective session.
     */
    @Query("""
            select p from GapCurvePoint p join fetch p.version v
            where p.tenor = :tenor and v.dataDate between :from and :to
              and v.id = (select max(v2.id) from GapCurveVersion v2 where v2.dataDate = v.dataDate)
            order by v.dataDate asc""")
    List<GapCurvePoint> findDailySeries(@Param("tenor") String tenor, @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /** Points of a tenor before a date, newest (date, id) first; page size 1 gives the last session before it. */
    @Query("""
            select p from GapCurvePoint p join fetch p.version v
            where p.tenor = :tenor and v.dataDate < :before
            order by v.dataDate desc, v.id desc""")
    List<GapCurvePoint> findLatestBefore(@Param("tenor") String tenor, @Param("before") LocalDate before,
            Pageable limit);
}
