package com.example.lineartapp

import android.graphics.*
import android.util.Log
import kotlin.math.*

object LineArtProcessor {

    private const val TAG = "LineArtProcessor"

    fun scaleBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
        val maxDimension = max(bitmap.width, bitmap.height)
        if (maxDimension <= maxSize) return bitmap
        val scale = maxSize.toFloat() / maxDimension
        val newWidth = (bitmap.width * scale).toInt()
        val newHeight = (bitmap.height * scale).toInt()
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    fun convertToLineArt(
        bitmap: Bitmap,
        thickness: Int,
        edgeThreshold: Int,
        smoothStrength: Int,
        closeStrength: Int,
        enableBgRemove: Boolean,
        roiRect: Rect?
    ): Bitmap {
        // 1. 缩放确保处理速度
        var processed = scaleBitmap(bitmap, 600)

        // 2. 智能去背景 (仿照JS版本的颜色相似度算法)
        if (enableBgRemove && roiRect != null && roiRect.width() > 10 && roiRect.height() > 10) {
            processed = removeBackgroundByColor(processed, roiRect)
        }

        // 3. 双边滤波降噪
        if (smoothStrength > 0) {
            processed = applyBilateralFilter(processed, smoothStrength)
        }

        // 4. 转灰度
        val grayBitmap = toGrayscale(processed)

        // 5. Sobel边缘检测
        val edgeBitmap = detectEdges(grayBitmap, edgeThreshold)

        // 6. 闭运算闭合轮廓
        val closedBitmap = if (closeStrength > 0) closeContours(edgeBitmap, closeStrength) else edgeBitmap

        // 7. 膨胀加粗线条
        val thickenedBitmap = if (thickness > 1) dilateEdges(closedBitmap, thickness) else closedBitmap

        // 8. 确保纯黑白输出 (白底黑线)
        return toPureBlackAndWhite(thickenedBitmap)
    }

    // 仿照JS的颜色相似度去背景
    private fun removeBackgroundByColor(bitmap: Bitmap, roiRect: Rect): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // 采样矩形内颜色
        val samples = mutableListOf< Triple<Int,Int,Int> >()
        val startX = max(0, roiRect.left)
        val startY = max(0, roiRect.top)
        val endX = min(w, roiRect.right)
        val endY = min(h, roiRect.bottom)

        val step = max(1, sqrt(((endX - startX) * (endY - startY) / 600.0)).toInt())
        for (y in startY until endY step step) {
            for (x in startX until endX step step) {
                val idx = y * w + x
                val color = pixels[idx]
                samples.add(Triple(Color.red(color), Color.green(color), Color.blue(color)))
            }
        }
        if (samples.isEmpty()) return bitmap

        val threshold = 55
        val outputPixels = IntArray(w * h)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val inside = x >= startX && x < endX && y >= startY && y < endY
                if (inside) {
                    outputPixels[idx] = pixels[idx]
                } else {
                    val r = Color.red(pixels[idx])
                    val g = Color.green(pixels[idx])
                    val b = Color.blue(pixels[idx])
                    var minDist = Float.MAX_VALUE
                    val sampleStep = max(1, samples.size / 300)
                    for (s in samples.indices step sampleStep) {
                        val (sr, sg, sb) = samples[s]
                        val dr = (r - sr).toFloat()
                        val dg = (g - sg).toFloat()
                        val db = (b - sb).toFloat()
                        val dist = sqrt(dr * dr + dg * dg + db * db)
                        if (dist < minDist) minDist = dist
                        if (minDist < threshold * 0.7f) break
                    }
                    if (minDist > threshold) {
                        outputPixels[idx] = Color.WHITE
                    } else {
                        outputPixels[idx] = pixels[idx]
                    }
                }
            }
        }
        result.setPixels(outputPixels, 0, w, 0, 0, w, h)
        return result
    }

    // 双边滤波简化版
    private fun applyBilateralFilter(bitmap: Bitmap, strength: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val output = IntArray(w * h)

        val radius = min(2 + strength / 2, 2)
        val sigmaColor = 30 + strength * 8

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val center = pixels[idx]
                val cr = Color.red(center)
                val cg = Color.green(center)
                val cb = Color.blue(center)

                var rSum = 0f
                var gSum = 0f
                var bSum = 0f
                var wSum = 0f

                for (ky in -radius..radius) {
                    for (kx in -radius..radius) {
                        val nx = x + kx
                        val ny = y + ky
                        if (nx in 0 until w && ny in 0 until h) {
                            val nIdx = ny * w + nx
                            val nr = Color.red(pixels[nIdx])
                            val ng = Color.green(pixels[nIdx])
                            val nb = Color.blue(pixels[nIdx])
                            val colorDist = sqrt(((nr - cr) * (nr - cr) + (ng - cg) * (ng - cg) + (nb - cb) * (nb - cb)).toFloat())
                            val spaceW = exp(-(kx * kx + ky * ky) / 2.5f)
                            val rangeW = exp(-(colorDist * colorDist) / (2 * sigmaColor * sigmaColor))
                            val weight = spaceW * rangeW
                            rSum += nr * weight
                            gSum += ng * weight
                            bSum += nb * weight
                            wSum += weight
                        }
                    }
                }
                if (wSum > 0) {
                    output[idx] = Color.rgb((rSum / wSum).toInt(), (gSum / wSum).toInt(), (bSum / wSum).toInt())
                } else {
                    output[idx] = center
                }
            }
        }
        result.setPixels(output, 0, w, 0, 0, w, h)
        return result
    }

    private fun toGrayscale(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val r = Color.red(pixels[i])
            val g = Color.green(pixels[i])
            val b = Color.blue(pixels[i])
            val gray = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
            pixels[i] = Color.rgb(gray, gray, gray)
        }
        result.setPixels(pixels, 0, w, 0, 0, w, h)
        return result
    }

    private fun detectEdges(bitmap: Bitmap, threshold: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val gray = IntArray(w * h)
        bitmap.getPixels(gray, 0, w, 0, 0, w, h)
        for (i in gray.indices) {
            gray[i] = Color.red(gray[i])
        }

        val output = IntArray(w * h) { Color.WHITE }

        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val idx = y * w + x
                val gx = -gray[idx - w - 1] + gray[idx - w + 1] - 2 * gray[idx - 1] + 2 * gray[idx + 1] - gray[idx + w - 1] + gray[idx + w + 1]
                val gy = -gray[idx - w - 1] - 2 * gray[idx - w] - gray[idx - w + 1] + gray[idx + w - 1] + 2 * gray[idx + w] + gray[idx + w + 1]
                val mag = hypot(gx.toDouble(), gy.toDouble()).toInt()
                if (mag > threshold) {
                    output[idx] = Color.BLACK
                }
            }
        }
        result.setPixels(output, 0, w, 0, 0, w, h)
        return result
    }

    private fun dilateEdges(bitmap: Bitmap, kernelSize: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val output = IntArray(w * h) { Color.WHITE }
        val rad = kernelSize / 2

        for (y in rad until h - rad) {
            for (x in rad until w - rad) {
                val idx = y * w + x
                if (pixels[idx] == Color.BLACK) {
                    for (ky in -rad..rad) {
                        for (kx in -rad..rad) {
                            output[(y + ky) * w + (x + kx)] = Color.BLACK
                        }
                    }
                }
            }
        }
        result.setPixels(output, 0, w, 0, 0, w, h)
        return result
    }

    private fun erodeEdges(bitmap: Bitmap, kernelSize: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val output = IntArray(w * h) { Color.WHITE }
        val rad = kernelSize / 2

        for (y in rad until h - rad) {
            for (x in rad until w - rad) {
                var isBlack = true
                for (ky in -rad..rad) {
                    for (kx in -rad..rad) {
                        if (pixels[(y + ky) * w + (x + kx)] != Color.BLACK) {
                            isBlack = false
                            break
                        }
                    }
                }
                if (isBlack) {
                    output[y * w + x] = Color.BLACK
                }
            }
        }
        result.setPixels(output, 0, w, 0, 0, w, h)
        return result
    }

    private fun closeContours(bitmap: Bitmap, strength: Int): Bitmap {
        val dilated = dilateEdges(bitmap, strength + 1)
        return erodeEdges(dilated, strength)
    }

    private fun toPureBlackAndWhite(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val brightness = Color.red(pixels[i])
            if (brightness < 128) {
                pixels[i] = Color.BLACK
            } else {
                pixels[i] = Color.WHITE
            }
        }
        result.setPixels(pixels, 0, w, 0, 0, w, h)
        return result
    }
}