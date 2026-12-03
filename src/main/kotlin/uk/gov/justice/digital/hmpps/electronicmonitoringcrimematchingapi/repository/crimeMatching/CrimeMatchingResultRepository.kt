package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.crimeMatching

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.entity.CrimeMatchingResult
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.projection.ContextualReportCrimeMatchingResultProjection
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.projection.CrimeMatchingDetailsProjection
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.projection.CrimeMatchingResultProjection
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.projection.CrimeMatchingResultSummaryProjection
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.projection.ZeroPrecisionCrimeMatchProjection
import java.time.Instant
import java.util.UUID

@Repository
interface CrimeMatchingResultRepository : JpaRepository<CrimeMatchingResult, UUID> {
  @Query(
    value = """
      WITH latest_per_version AS (
        SELECT
          cb.batch_id                  AS batch_id,
          c.police_force_area          AS police_force_area,
          c.crime_reference            AS crime_reference,
          cv.crime_type_id             AS crime_type_id,
          cv.crime_date_time_from      AS crime_date_time_from,
          cv.crime_date_time_to        AS crime_date_time_to,
          cv.latitude                  AS crime_latitude,
          cv.longitude                 AS crime_longitude,
          cv.easting                   AS crime_easting,
          cv.northing                  AS crime_northing,
          cv.crime_text                AS crime_text,
          mr.id                        AS matching_result_id,
          ROW_NUMBER() OVER (
            PARTITION BY cb.id, cv.id
            ORDER BY run.matching_ended DESC, run.id DESC
          ) AS rn
        FROM crime_version cv
        JOIN crime_batch cb ON cb.id = cv.crime_batch_id
        JOIN crime c ON c.id = cv.crime_id
        JOIN crime_matching_result mr ON mr.crime_version_id = cv.id
        JOIN crime_matching_run run ON run.id = mr.crime_matching_run_id
        WHERE cb.id = ANY(:batchIds)
          AND run.crime_batch_id = cb.id
      )
      SELECT
        lpv.police_force_area          AS policeForceArea,
        lpv.batch_id                   AS batchId,
        lpv.crime_reference            AS crimeReference,
        lpv.crime_type_id              AS crimeTypeId,
        lpv.crime_date_time_from       AS crimeDateTimeFrom,
        lpv.crime_date_time_to         AS crimeDateTimeTo,
        lpv.crime_latitude             AS crimeLatitude,
        lpv.crime_longitude            AS crimeLongitude,
        lpv.crime_easting              AS crimeEasting,
        lpv.crime_northing             AS crimeNorthing,
        lpv.crime_text                 AS crimeText,
        dw.address                     AS address,
        dw.date_of_birth               AS dateOfBirth,
        dw.device_id                   AS deviceId,
        dw.device_serial_number        AS deviceSerialNumber,
        dw.device_name                 AS deviceName,
        dw.identifier                  AS identifier,
        dw.name                        AS name,
        dw.nomis_id                    AS nomisId,
        dw.pnc_ref                     AS pncRef
      FROM latest_per_version lpv
      JOIN crime_matching_result_device_wearer dw
        ON dw.crime_matching_result_id = lpv.matching_result_id
      WHERE lpv.rn = 1
      ORDER BY lpv.batch_id, lpv.crime_reference, dw.device_id
    """,
    nativeQuery = true,
  )
  fun findLatestCrimeMatchesByBatchIds(
    batchIds: Array<UUID>,
  ): List<CrimeMatchingResultProjection>

  @Query(
    value = """
      SELECT
        c.police_force_area,
        cb.batch_id,
        c.crime_reference,
        cmrdw.device_serial_number,
        cmr.created_at AS matched_at,
        COUNT(*) FILTER (
            WHERE cmrp.precision = 0
        ) AS zero_precision_position_count
      FROM crime c
      JOIN crime_version cv
        ON cv.crime_id = c.id
      JOIN crime_matching_result cmr
        ON cmr.crime_version_id = cv.id
      JOIN crime_matching_result_device_wearer cmrdw
        ON cmrdw.crime_matching_result_id = cmr.id
      JOIN crime_matching_result_position cmrp
        ON cmrp.crime_matching_result_device_wearer_id = cmrdw.id
      JOIN crime_batch cb
        ON cb.id = cv.crime_batch_id
      WHERE
        (CAST(:from AS timestamp) IS NULL OR cmr.created_at >= :from)
        AND (CAST(:to AS timestamp) IS NULL OR cmr.created_at < :to)
      GROUP BY
        c.police_force_area,
        cb.batch_id,
        c.crime_reference,
        cmrdw.id,
        cmrdw.device_serial_number,
        cmr.created_at
      HAVING COUNT(*) FILTER (
        WHERE cmrp.precision = 0
      ) > 0
      ORDER BY cmr.created_at DESC, c.crime_reference, cmrdw.id DESC
    """,
    nativeQuery = true,
  )
  fun findZeroPrecisionCrimeMatches(
    from: Instant?,
    to: Instant?,
    pageable: Pageable,
  ): Page<ZeroPrecisionCrimeMatchProjection>

  @Query(
    value = """
    SELECT
      cb.batch_id AS batchId,
      c.crime_reference AS crimeReference,
      cv.crime_type_id AS crimeTypeId,
      cv.crime_date_time_from AS crimeDateTimeFrom,
      cv.crime_date_time_to AS crimeDateTimeTo,
      cmr.created_at AS matchingResultCreatedAt,
      dw.address AS address,
      dw.date_of_birth AS dateOfBirth,
      dw.identifier AS identifier,
      dw.name AS name,
      dw.pnc_ref AS pncRef,
      dw.device_id AS deviceId
    FROM crime_matching_result cmr
    JOIN crime_version cv ON cv.id = cmr.crime_version_id
    JOIN crime c ON c.id = cv.crime_id
    JOIN crime_batch cb ON cb.id = cv.crime_batch_id
    JOIN crime_matching_result_device_wearer dw
      ON dw.crime_matching_result_id = cmr.id
    WHERE dw.id = :deviceWearerId
  """,
    nativeQuery = true,
  )
  fun findContextualReportCrimeMatchingResult(
    @Param("deviceWearerId") deviceWearerId: UUID,
  ): ContextualReportCrimeMatchingResultProjection?

  @Query(
    value = """
      SELECT
        c.police_force_area,
        cb.batch_id,
        COUNT(cmrdw.id) AS automated_matches
      FROM crime_batch cb
       LEFT JOIN crime_version cv
         ON cv.crime_batch_id = cb.id
       LEFT JOIN crime c
         ON c.id = cv.crime_id
       LEFT JOIN crime_matching_result cmr
         ON cmr.crime_version_id = cv.id
           AND cmr.crime_matching_run_id = (
             SELECT r.id
             FROM crime_matching_run r
             WHERE r.crime_batch_id = cb.id
             ORDER BY r.matching_ended DESC, r.id DESC
             LIMIT 1
           )
       LEFT JOIN crime_matching_result_device_wearer cmrdw
         ON cmrdw.crime_matching_result_id = cmr.id
      WHERE
          (CAST(:policeForceArea AS VARCHAR) IS NULL OR c.police_force_area = :policeForceArea)
        AND (CAST(:from AS timestamp) IS NULL OR cb.created_at >= :from)
        AND (CAST(:to AS timestamp) IS NULL OR cb.created_at < :to)
      GROUP BY cb.id, cb.created_at, c.police_force_area
      ORDER BY cb.created_at DESC, cb.id DESC
    """,
    countQuery = """
      SELECT COUNT(*)
      FROM (
        SELECT cb.id
        FROM crime_batch cb
        LEFT JOIN crime_version cv
          ON cv.crime_batch_id = cb.id
        LEFT JOIN crime c
          ON c.id = cv.crime_id
        WHERE
            (CAST(:policeForceArea AS VARCHAR) IS NULL OR c.police_force_area = :policeForceArea)
          AND (CAST(:from AS timestamp) IS NULL OR cb.created_at >= :from)
          AND (CAST(:to AS timestamp) IS NULL OR cb.created_at < :to)
        GROUP BY cb.id, cb.created_at, c.police_force_area
      ) summary
    """,
    nativeQuery = true,
  )
  fun findCrimeMatchingResultSummary(
    @Param("policeForceArea") policeForceArea: String?,
    @Param("from") from: Instant?,
    @Param("to") to: Instant?,
    pageable: Pageable,
  ): Page<CrimeMatchingResultSummaryProjection>

  @Query(
    value = """
      SELECT
        cb.created_at,
        c.police_force_area,
        cb.batch_id,
        c.crime_reference,
        cv.crime_type_id,
        cv.crime_text,
        cmrdw.identifier,
        cmrdw.name
      FROM crime c
       JOIN crime_version cv
          ON cv.crime_id = c.id
       JOIN crime_matching_result cmr
          ON cmr.crime_version_id = cv.id
           AND cmr.crime_matching_run_id = (
             SELECT r.id
             FROM crime_matching_run r
             WHERE r.crime_batch_id = cv.crime_batch_id
             ORDER BY r.matching_ended DESC, r.id DESC
             LIMIT 1
           )
     JOIN crime_matching_result_device_wearer cmrdw
          ON cmrdw.crime_matching_result_id = cmr.id
     JOIN crime_batch cb
          ON cb.id = cv.crime_batch_id
      WHERE
          (CAST(:from AS timestamp) IS NULL OR cb.created_at >= :from)
        AND (CAST(:to AS timestamp) IS NULL OR cb.created_at < :to)
        AND (CAST(:policeForceArea AS VARCHAR) IS NULL OR c.police_force_area = :policeForceArea)
      ORDER BY cb.created_at DESC, cb.id DESC, cmrdw.id DESC 
    """,
    countQuery = """
      SELECT COUNT(*)
      FROM crime c
      JOIN crime_version cv
        ON cv.crime_id = c.id
      JOIN crime_matching_result cmr
        ON cmr.crime_version_id = cv.id
       AND cmr.crime_matching_run_id = (
         SELECT r.id
         FROM crime_matching_run r
         WHERE r.crime_batch_id = cv.crime_batch_id
         ORDER BY r.matching_ended DESC, r.id DESC
         LIMIT 1
       )
      JOIN crime_matching_result_device_wearer cmrdw
        ON cmrdw.crime_matching_result_id = cmr.id
      JOIN crime_batch cb
        ON cb.id = cv.crime_batch_id
      WHERE
          (CAST(:from AS timestamp) IS NULL OR cb.created_at >= :from)
        AND (CAST(:to AS timestamp) IS NULL OR cb.created_at < :to)
        AND (CAST(:policeForceArea AS VARCHAR) IS NULL OR c.police_force_area = :policeForceArea)
    """,
    nativeQuery = true,
  )
  fun findCrimeMatchingDetails(
    @Param("policeForceArea") policeForceArea: String?,
    @Param("from") from: Instant?,
    @Param("to") to: Instant?,
    pageable: Pageable,
  ): Page<CrimeMatchingDetailsProjection>
}
