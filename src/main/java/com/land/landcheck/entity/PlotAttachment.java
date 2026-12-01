package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 地块附件实体，对应 plot_attachment 表，保存权属与佐证材料。
 */
@Data
@TableName("plot_attachment")
public class PlotAttachment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long plotId;
    private String fileName;
    private String originalName;
    private String fileType;
    private String filePath;
    private Long fileSize;
    private Long uploaderId;
    private LocalDateTime uploadTime;
    private String remark;
}
