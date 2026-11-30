package com.abel.hyperosglass.os4;

import android.content.Context;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ConstraintSet XML → 运行时约束应用器（移植自 HyperModifier 的 MediaConstraintPlan）。
 *
 * <p>系统布局 XML 是编译进 APK 的资源，运行期无法直接改成别的几何；但
 * {@code androidx.constraintlayout.widget.ConstraintSet} 暴露了
 * {@code getConstraint(int)}，其 {@code layout} 字段就是可写的约束值。
 * 所以做法是：自己解析一段 ConstraintSet XML（只认 {@code <Constraint>}），
 * 编译成「viewId → 字段赋值」的计划，再逐条写进去。
 *
 * <p>计划按 Resources + Configuration 缓存；不持有 View / Context。
 */
final class MediaConstrain {
    /** XML 属性名 → ConstraintWidget 字段名。 */
    private static final Map<String, String> FIELDS = new HashMap<>();
    private static final Map<ResourcesKey, Map<String, Plan>> CACHE = new HashMap<>();

    private static final ClassValue<Access> ACCESS = new ClassValue<Access>() {
        @Override
        protected Access computeValue(Class<?> type) {
            return new Access(type);
        }
    };

    static {
        String[][] fields = {
                {"layout_width", "mWidth"}, {"layout_height", "mHeight"},
                {"layout_marginStart", "startMargin"}, {"layout_marginEnd", "endMargin"},
                {"layout_marginLeft", "leftMargin"}, {"layout_marginRight", "rightMargin"},
                {"layout_marginTop", "topMargin"}, {"layout_marginBottom", "bottomMargin"},
                {"layout_goneMarginStart", "goneStartMargin"}, {"layout_goneMarginEnd", "goneEndMargin"},
                {"layout_goneMarginTop", "goneTopMargin"}, {"layout_goneMarginBottom", "goneBottomMargin"},
                {"layout_constraintHorizontal_bias", "horizontalBias"},
                {"layout_constraintVertical_bias", "verticalBias"},
                {"layout_constraintHorizontal_chainStyle", "horizontalChainStyle"},
                {"layout_constraintVertical_chainStyle", "verticalChainStyle"},
                {"layout_constraintDimensionRatio", "dimensionRatio"},
                {"layout_constraintWidth_percent", "matchConstraintPercentWidth"},
                {"layout_constraintHeight_percent", "matchConstraintPercentHeight"},
                {"layout_constraintGuide_begin", "guideBegin"},
                {"layout_constraintGuide_end", "guideEnd"},
                {"layout_constraintGuide_percent", "guidePercent"},
        };
        for (String[] field : fields) {
            FIELDS.put(field[0], field[1]);
        }
        for (String side : new String[]{"Start", "End", "Left", "Right", "Top", "Bottom", "Baseline"}) {
            for (String other : new String[]{"Start", "End", "Left", "Right", "Top", "Bottom", "Baseline"}) {
                FIELDS.put("layout_constraint" + side + "_to" + other + "Of",
                        Character.toLowerCase(side.charAt(0)) + side.substring(1) + "To" + other);
            }
        }
    }

    private MediaConstrain() {
    }

    /** 把一段 ConstraintSet XML 应用到给定 ConstraintSet 实例。 */
    static boolean apply(Context context, Object set, String xml) {
        if (context == null || set == null || xml == null || xml.isEmpty() || xml.length() > 64 * 1024) {
            return false;
        }
        Plan plan = resolve(context, xml);
        if (plan == null || plan.targets.length == 0) {
            return false;
        }
        Access access = ACCESS.get(set.getClass());
        if (access.getConstraint == null) {
            return false;
        }
        boolean changed = false;
        // 逐条容错：某个字段在本 ROM 上不存在时只跳过那一个值，不能让整份布局半生不熟。
        for (Target target : plan.targets) {
            try {
                Object constraint = access.getConstraint.invoke(set, target.id);
                if (constraint == null) {
                    continue;
                }
                Object layout = get(constraint, "layout");
                for (Assignment value : target.values) {
                    try {
                        put(layout, value.field, value.value);
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                    }
                }
                if (target.visibility >= 0) {
                    try {
                        Object properties = get(constraint, "propertySet");
                        put(properties, "visibility", target.visibility);
                        put(properties, "mVisibilityMode", 0);
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                    }
                }
                changed = true;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return changed;
    }

    /** 直接改某个 view 在约束里的高度（dp/px 已换算）。 */
    static void setHeight(Object set, int viewId, int heightPx) {
        if (set == null || viewId == 0) {
            return;
        }
        Object layout = layout(set, viewId);
        if (layout != null) {
            setInt(layout, "mHeight", heightPx);
        }
    }

    static Object layout(Object set, int viewId) {
        if (set == null || viewId == 0) {
            return null;
        }
        try {
            Object constraint = set.getClass().getMethod("getConstraint", int.class).invoke(set, viewId);
            return get(constraint, "layout");
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    /** 读约束里某个 view 的整数字段（宽度等）。 */
    static int getInt(Object set, int viewId, String fieldName, int fallback) {
        Object layout = layout(set, viewId);
        if (layout == null) {
            return fallback;
        }
        try {
            Field field = layout.getClass().getField(fieldName);
            return field.getInt(layout);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return fallback;
        }
    }

    static void setInt(Object target, String fieldName, int value) {
        if (target == null) {
            return;
        }
        try {
            Field field = target.getClass().getField(fieldName);
            field.setInt(target, value);
        } catch (ReflectiveOperationException ignored) {
            // 不同 ConstraintLayout 版本字段略有出入，跳过即可。
        }
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static int id(Context context, String name) {
        return context.getResources().getIdentifier(name, "id", context.getPackageName());
    }

    /* ------------------------------------------------------------------ */

    private static Plan resolve(Context context, String xml) {
        ResourcesKey key = new ResourcesKey(context.getPackageName(),
                context.getResources().getConfiguration());
        synchronized (CACHE) {
            Map<String, Plan> plans = CACHE.get(key);
            if (plans == null) {
                plans = new HashMap<>();
                CACHE.put(key, plans);
            }
            Plan plan = plans.get(xml);
            if (plan == null) {
                plan = compile(context, xml);
                if (plan != null) {
                    plans.put(xml, plan);
                }
            }
            return plan;
        }
    }

    private static Plan compile(Context context, String xml) {
        try {
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(new StringReader(xml));
            List<Target> targets = new ArrayList<>();
            int count = 0;
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.getEventType() != XmlPullParser.START_TAG
                        || !"Constraint".equals(parser.getName())) {
                    continue;
                }
                if (++count > 48) {
                    return null;
                }
                String name = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "id");
                if (name == null) {
                    continue;
                }
                int id = parseTarget(context, name);
                if (id <= 0) {
                    continue;
                }
                List<Assignment> values = new ArrayList<>();
                int visibility = -1;
                for (int i = 0; i < parser.getAttributeCount(); i++) {
                    String attribute = parser.getAttributeName(i);
                    String value = parser.getAttributeValue(i);
                    if ("visibility".equals(attribute)) {
                        if ("gone".equals(value) || "8".equals(value)) {
                            visibility = 8;
                        } else if ("invisible".equals(value) || "4".equals(value)) {
                            visibility = 4;
                        } else if ("visible".equals(value) || "0".equals(value)) {
                            visibility = 0;
                        }
                        continue;
                    }
                    if ("layout_margin".equals(attribute)) {
                        int margin = parseDimension(context, value);
                        for (String side : new String[]{"left", "right", "top", "bottom"}) {
                            values.add(new Assignment(side + "Margin", margin));
                        }
                        continue;
                    }
                    String field = FIELDS.get(attribute);
                    if (field == null) {
                        continue;
                    }
                    Object parsed;
                    if (attribute.endsWith("Of")) {
                        parsed = parseTarget(context, value);
                    } else if (attribute.endsWith("chainStyle")) {
                        parsed = parseChainStyle(value);
                    } else if (attribute.endsWith("Ratio")) {
                        parsed = value;
                    } else if (attribute.endsWith("bias") || attribute.endsWith("percent")) {
                        parsed = Float.parseFloat(value.trim());
                    } else {
                        parsed = parseDimension(context, value);
                    }
                    values.add(new Assignment(field, parsed));
                }
                targets.add(new Target(id, visibility, values.toArray(new Assignment[0])));
            }
            return new Plan(targets.toArray(new Target[0]));
        } catch (Exception error) {
            LogUtil.log("[大封面] 约束 XML 解析失败: " + error);
            return null;
        }
    }

    /** 支持 {@code parent} / {@code -1} / {@code @id/xxx}；{@code -1} 表示「无约束」。 */
    static int parseTarget(Context context, String value) {
        if (value == null || "parent".equals(value)) {
            return 0;
        }
        if ("-1".equals(value)) {
            return -1;
        }
        String name = value.startsWith("@") ? value.substring(value.indexOf('/') + 1) : value;
        return id(context, name);
    }

    static int parseDimension(Context context, String value) {
        String dimension = value.trim();
        if ("wrap_content".equals(dimension)) {
            return -2;
        }
        if ("match_parent".equals(dimension) || "fill_parent".equals(dimension)) {
            return -1;
        }
        float multiplier = 1f;
        if (dimension.endsWith("dip") || dimension.endsWith("dp")) {
            multiplier = context.getResources().getDisplayMetrics().density;
            dimension = dimension.replaceFirst("(dip|dp)$", "");
        } else if (dimension.endsWith("sp")) {
            multiplier = context.getResources().getDisplayMetrics().scaledDensity;
            dimension = dimension.substring(0, dimension.length() - 2);
        } else if (dimension.endsWith("px")) {
            dimension = dimension.substring(0, dimension.length() - 2);
        }
        return Math.round(Float.parseFloat(dimension) * multiplier);
    }

    private static int parseChainStyle(String value) {
        if ("spread_inside".equals(value)) {
            return 1;
        }
        if ("packed".equals(value)) {
            return 2;
        }
        return 0;
    }

    private static Object get(Object object, String name)
            throws IllegalAccessException, NoSuchFieldException {
        if (object == null) {
            return null;
        }
        Field field = object.getClass().getField(name);
        return field.get(object);
    }

    private static void put(Object object, String name, Object value)
            throws IllegalAccessException, NoSuchFieldException {
        if (object == null) {
            return;
        }
        Field field = object.getClass().getField(name);
        field.set(object, value);
    }

    private static final class Access {
        final Method getConstraint;

        Access(Class<?> type) {
            Method method = null;
            try {
                method = type.getMethod("getConstraint", int.class);
            } catch (NoSuchMethodException ignored) {
                // 旧版 ConstraintLayout 没有该入口，本次改动就不生效。
            }
            getConstraint = method;
        }
    }

    private static final class Assignment {
        final String field;
        final Object value;

        Assignment(String field, Object value) {
            this.field = field;
            this.value = value;
        }
    }

    private static final class Target {
        final int id;
        final int visibility;
        final Assignment[] values;

        Target(int id, int visibility, Assignment[] values) {
            this.id = id;
            this.visibility = visibility;
            this.values = values;
        }
    }

    private static final class Plan {
        final Target[] targets;

        Plan(Target[] targets) {
            this.targets = targets;
        }
    }

    /** Resources + Configuration 的轻量键（避免把 Resources 当 key 泄漏）。 */
    private static final class ResourcesKey {
        final String packageName;
        final int densityDpi;
        final int screenWidthDp;
        final int orientation;

        ResourcesKey(String packageName, android.content.res.Configuration config) {
            this.packageName = packageName;
            this.densityDpi = config.densityDpi;
            this.screenWidthDp = config.screenWidthDp;
            this.orientation = config.orientation;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof ResourcesKey)) {
                return false;
            }
            ResourcesKey key = (ResourcesKey) other;
            return densityDpi == key.densityDpi && screenWidthDp == key.screenWidthDp
                    && orientation == key.orientation && packageName.equals(key.packageName);
        }

        @Override
        public int hashCode() {
            return packageName.hashCode() * 31 + densityDpi * 17 + screenWidthDp * 7 + orientation;
        }
    }
}
