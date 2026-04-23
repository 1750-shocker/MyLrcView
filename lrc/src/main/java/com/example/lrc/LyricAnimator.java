package com.example.lrc;

import android.view.View;

import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/**
 * 弹簧驱动的滚动动画：holds the current scrollY and animates to targets.
 * 每帧更新后调用 view.invalidate() 重绘。
 */
class LyricAnimator {

    private final View view;
    private final FloatValueHolder holder = new FloatValueHolder();
    private final SpringAnimation spring;

    LyricAnimator(View view) {
        this.view = view;
        spring = new SpringAnimation(holder);
        spring.setSpring(new SpringForce()
                .setStiffness(SpringForce.STIFFNESS_LOW)
                .setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY));
        spring.addUpdateListener((a, value, velocity) -> view.invalidate());
    }

    /** 当前值，onDraw 里读 */
    float getValue() {
        return holder.getValue();
    }

    /** 无动画直接定位，初始化/尺寸变化/歌词切换用 */
    void snapTo(float value) {
        if (spring.isRunning()) spring.cancel();
        holder.setValue(value);
        view.invalidate();
    }

    /** 平滑过渡到 target，进度切行时用 */
    void animateTo(float target) {
        spring.animateToFinalPosition(target);
    }

    /** 打断正在进行的动画（手指触控时用） */
    void cancel() {
        if (spring.isRunning()) spring.cancel();
    }
}
