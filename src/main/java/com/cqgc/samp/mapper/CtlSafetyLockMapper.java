package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.CtlSafetyLock;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 安全锁 Mapper。
 */
@Mapper
public interface CtlSafetyLockMapper {

    @Select("SELECT * FROM ctl_safety_lock WHERE device_id = #{deviceId} AND del_flag = 0 "
            + "AND release_time IS NULL ORDER BY id DESC LIMIT 1")
    CtlSafetyLock findActiveByDeviceId(@Param("deviceId") Long deviceId);

    /** 全部生效中的安全锁（未释放），用于设备列表批量标注 */
    @Select("SELECT * FROM ctl_safety_lock WHERE del_flag = 0 AND release_time IS NULL ORDER BY id DESC")
    List<CtlSafetyLock> listActive();
}
