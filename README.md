# 影像輪廓分割

## 摘要
本專題以 Java 實作影像前景偵測、輪廓描繪與分割結果可視化。程式先估計背景顏色，依據色彩距離與灰階範圍建立前景遮罩，接著進行形態學侵蝕/膨脹去噪與連通元件過濾，最後輸出二值化、輪廓與分割覆蓋圖，並印出偵測物件數量。

## 研究目標
1. 以背景色估計與色彩距離建立前景遮罩。
2. 透過形態學處理與連通元件過濾改善雜訊與破碎區域。
3. 輸出二值化結果、輪廓影像與分割覆蓋影像。
4. 以重心分群估計物件分布並輸出偵測數量。

## 系統設計
### 1. 背景估計與前景遮罩
- 取影像四周邊界像素平均色當作背景色。
- 以色彩距離門檻與灰階範圍建立前景遮罩。

### 2. 形態學處理
- 先侵蝕再膨脹，降低孤立雜訊與填補小缺口。
- 依需求再進一步膨脹強化前景區域。

### 3. 連通元件過濾與標記
- BFS 標記連通區域，濾除小於門檻的區塊。
- 計算每個區塊的重心，依 x 方向分群估計物件數。

### 4. 視覺化輸出
- 二值化圖：前景為紅色、背景為黃色。
- 輪廓圖：白底上以紅色描邊。
- 分割圖：在原圖上以半透明紅色覆蓋前景。

## 操作流程
1. 準備輸入圖片 `image.png`（可替換為其他圖片）。
2. 編譯與執行程式。
3. 取得輸出影像與主控台偵測結果。

## 時間複雜度分析
令 $w$、$h$ 為影像寬高，$n = w \times h$。
- 背景估計：$O(w + h)$
- 前景遮罩建立：$O(n)$
- 形態學處理：$O(n)$（每次操作）
- 連通元件標記：$O(n)$
- 影像輸出：$O(n)$

整體時間複雜度約為 $O(n)$，空間複雜度為 $O(n)$。

## 程式檔案
1. `src/main/java/com/imageprocessing/MomentsThreshold.java`
   - 主程式，包含前景遮罩、形態學、輪廓偵測與分割輸出。
2. `image.png`
   - 輸入圖片。
3. `output_moments_threshold.png`
   - 二值化輸出。
4. `output_contours.png`
   - 輪廓輸出。
5. `output_segmentation.png`
   - 分割覆蓋輸出。

## 執行方式
### 編譯
```bash
javac -d out src/main/java/com/imageprocessing/MomentsThreshold.java
```

### 執行
```bash
java -cp out com.imageprocessing.MomentsThreshold
```

程式會讀取同資料夾的 `image.png`，輸出：
- `output_moments_threshold.png`
- `output_contours.png`
- `output_segmentation.png`

## 範例輸出
### 主控台輸出
```
=== Image Segmentation ===
Saved to: ./output_moments_threshold.png
Detecting contours...
Saved to: ./output_contours.png
Performing segmentation...
Detected 3 objects
Saved to: ./output_segmentation.png
Done!
```

### 影像輸出特徵
1. 二值化圖：前景紅色、背景黃色。
2. 輪廓圖：白底紅色邊界。
3. 分割圖：原圖上覆蓋紅色區域。

## 注意事項
1. 請確認 `image.png` 路徑正確且格式可被 ImageIO 讀取。
2. 目前前景判斷門檻為固定值（色彩距離與灰階範圍），若圖片背景差異大可調整程式參數。
3. 連通元件過濾門檻為 150 像素，過小可能產生雜訊，過大可能漏掉小物件。

## 結論
本實作展示以背景估計結合形態學處理來完成影像分割與輪廓偵測，並以可視化輸出與偵測數量統計協助分析。適合作為影像處理課程與入門實作的範例，也能延伸為更進階的分割與特徵分析應用。
