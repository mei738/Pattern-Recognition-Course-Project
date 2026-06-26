# MagicFace — 实时 AR 人脸特效贴纸

## 功能概述

MagicFace 是基于 **CameraX + Google ML Kit** 的 Android AR 人脸贴纸模块，可在相机预览中实时检测人脸，并将虚拟贴纸精准绘制在面部对应位置。

## 贴纸列表

| 贴纸 | ID | 锚点类型 | 说明 |
|------|-----|---------|------|
| 猫耳朵 | `cat_ears` | HAT（头顶） | 粉色猫耳，锚定于眼鼻上方头顶位置 |
| 墨镜 | `glasses` | EYE_OVERLAY（眼部） | 深色墨镜，锚定于双眼之间 |
| 面具 | `mask` | FACE_MASK（全脸） | 金色面具带眼洞，覆盖全脸 |
| 胡子 | `beard` | MOUTH（嘴部） | 棕色山羊胡，锚定于嘴角下方 |

## 核心架构

```
magicFace/
├── camera/          # 相机管理（CameraX 生命周期）
├── face/            # 人脸检测（ML Kit）+ 帧间追踪（EMA 平滑）
├── sticker/
│   ├── model/       # 贴纸数据模型 + 锚点类型枚举
│   └── renderer/    # 贴纸渲染器（矩阵变换 + Canvas 绘制）
├── ui/
│   ├── MagicFaceActivity  # 主界面（相机预览 + 底部贴纸栏 + 拍照）
│   ├── overlay/     # AR 叠加层（自定义 View）
│   └── selector/    # 贴纸选择器（RecyclerView）
└── util/            # 坐标映射（传感器 → 视图）
```

## 技术细节

### 人脸检测
- **引擎**：Google ML Kit Face Detection
- **模式**：`PERFORMANCE_MODE_ACCURATE` + 全部关键点
- **分辨率**：640×480，每 3 帧处理一次
- **关键点**：左/右眼、鼻子、左/右嘴角、嘴底、左/右耳

### 人脸追踪
- **优先**：ML Kit 内置 `trackingId`
- **回退**：IoU（交并比）匹配，阈值 0.3
- **平滑**：EMA（指数移动平均），位置系数 0.55、大小 0.45、旋转 0.40
- **丢失判定**：连续 5 帧未匹配即丢弃

### 贴纸渲染
- 通过面部关键点计算锚点坐标（非粗糙人脸框）
- 构建 Matrix（平移 → 旋转 → 缩放）进行 Canvas 绘制
- 锚点类型决定贴纸参考位置（头顶/眼部/鼻子/嘴部/全脸）

### 拍照保存
- 捕捉原始帧 → 合成 AR 贴纸 → 通过 MediaStore 写入系统相册
- 自动处理照片旋转（逆时针纠正 sensor 角度）

## 集成方式

本模块已作为 library 集成到主项目：

1. `settings.gradle` 中已添加 `include ':magicFace'`
2. `app/build.gradle` 中已添加 `implementation project(':magicFace')`
3. 通过显式 Intent 从主页面「体验区 → AR Magic Face」按钮进入
4. 入口 Activity：`com.ai.magicface.ui.MagicFaceActivity`

## 依赖

- AndroidX CameraX 1.2.3
- Google ML Kit Face Detection 16.1.5
- ARouter（路由注解）
- AndroidX AppCompat / RecyclerView / ConstraintLayout

## 贴纸素材

位于 `src/main/assets/stickers/`，格式为带透明通道的 PNG：

- `cat_ears.png`
- `glasses.png`
- `mask.png`
- `beard.png`
