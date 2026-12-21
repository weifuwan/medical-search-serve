package com.jiayuan.modules.research.dao;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.jiayuan.modules.research.dto.OracleDailyStatisticsDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Oracle statistics written by Yak Data Platform.
 *
 * <p>The metric table belongs to the medical-search application database.
 * Yak Data Platform writes one record per completed execution.</p>
 */
@Mapper
@DS("meta")
public interface OracleExecutionStatisticsDao {

    @Select("SELECT NVL(SUM(EXECUTION_DATA_COUNT), 0) " +
            "FROM CBDSES_YAK_EXECUTION_METRIC")
    Long sumExecutionDataCount();

    @Select("SELECT TO_CHAR(TRUNC(EXECUTION_START_TIME), 'YYYY-MM-DD') AS STAT_DATE, " +
            "       NVL(SUM(EXECUTION_DATA_COUNT), 0) AS TOTAL_COUNT " +
            "FROM CBDSES_YAK_EXECUTION_METRIC " +
            "WHERE EXECUTION_START_TIME >= #{startTime} " +
            "  AND EXECUTION_START_TIME < #{endTime} " +
            "GROUP BY TRUNC(EXECUTION_START_TIME) " +
            "ORDER BY TRUNC(EXECUTION_START_TIME)")
    List<OracleDailyStatisticsDTO> sumExecutionDataCountByDay(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );
}
