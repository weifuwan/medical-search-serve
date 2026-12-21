package com.jiayuan.modules.research.dao;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.research.dto.MysqlDailyStatisticsDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Yak Data Platform task execution statistics.
 *
 * <p>Uses a dedicated optional datasource so the statistics database does not
 * depend on the medical-search application's master datasource.</p>
 */
@Component
public class MysqlExecutionStatisticsDao {

    private static final String TOTAL_SQL =
            "SELECT COALESCE(SUM(execution_data_count), 0) FROM task_execution";

    private static final String DAILY_SQL =
            "SELECT DATE_FORMAT(execution_start_time, '%Y-%m-%d') AS stat_date, " +
            "       COALESCE(SUM(execution_data_count), 0) AS total_count " +
            "FROM task_execution " +
            "WHERE execution_start_time IS NOT NULL " +
            "  AND execution_start_time >= ? " +
            "  AND execution_start_time < ? " +
            "GROUP BY DATE(execution_start_time) " +
            "ORDER BY stat_date ASC";

    @Autowired(required = false)
    @Qualifier("jyDataPlatformJdbcTemplate")
    private JdbcTemplate jdbcTemplate;

    /**
     * Sum the data volume recorded by all task executions.
     */
    public Long sumExecutionDataCount() {
        return getJdbcTemplate().queryForObject(TOTAL_SQL, Long.class);
    }

    /**
     * Sum execution data volume by execution start date within [startTime, endTime).
     */
    public List<MysqlDailyStatisticsDTO> sumExecutionDataCountByDay(
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        return getJdbcTemplate().query(
                DAILY_SQL,
                (resultSet, rowNumber) -> {
                    MysqlDailyStatisticsDTO item = new MysqlDailyStatisticsDTO();
                    item.setStatDate(resultSet.getString("stat_date"));
                    item.setTotalCount(resultSet.getLong("total_count"));
                    return item;
                },
                Timestamp.valueOf(startTime),
                Timestamp.valueOf(endTime)
        );
    }

    private JdbcTemplate getJdbcTemplate() {
        if (jdbcTemplate == null) {
            throw new BizException("未配置 Yak Data Platform MySQL 数据源，请设置 JY_DATASOURCE_URL、JY_DATASOURCE_USERNAME 和 JY_DATASOURCE_PASSWORD");
        }
        return jdbcTemplate;
    }
}
