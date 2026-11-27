package net.yg.displaywire.compat.create;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 各显示源自带的配置项（信息依据各源的 {@code initConfigurationWidgets} 源码）。
 *
 * <p>控件本身是各源用 {@code ModularGuiLineBuilder} 自绘的，无法通用渲染，
 * 因此这里固化「选项列表 + 写进 sourceConfig 的 NBT 键 + 文案前缀」，
 * 由本模组的面板以「◀ 选项 ▶」的形式提供，写回 {@code sourceConfig} 后交给源自己解析。
 *
 * <p>覆盖两类：
 * <ul>
 *   <li>Create 本体：容器存量、转速、应力、红石、时间、列表格式</li>
 *   <li>Aeronautics / Simulated：速度、姿态、光学、激光、高度、便携引擎、导航台、气体</li>
 * </ul>
 * 表里没有的源会尝试反射探测（{@code getSelectionKey()} / {@code getOptions()}）。
 */
public final class SourceOptions {

    public record Spec(String nbtKey, String langRoot, List<String> options) {
        public String labelAt(final int index) {
            return options.get(Math.floorMod(index, options.size()));
        }

        public Component displayName(final int index) {
            return Component.translatable(langRoot + "." + labelAt(index));
        }
    }

    /** {@link Spec#langRoot()} 以此开头时，选项文字本身就是可读文本（不走翻译键）。 */
    public static final String LITERAL_MARKER = "#literal";

    private static final Map<String, Spec> DETECTED = new HashMap<>();
    private static final Map<String, Spec> TABLE = new LinkedHashMap<>();

    static {
        // ---------------- Create 本体 ----------------
        TABLE.put("create:fill_level", new Spec("Mode", "create.display_source.fill_level",
            List.of("percent", "progress_bar")));
        TABLE.put("create:kinetic_speed", new Spec("Directional", "create.display_source.kinetic_speed",
            List.of("absolute", "directional")));
        TABLE.put("create:kinetic_stress", new Spec("Mode", "create.display_source.kinetic_stress",
            List.of("progress_bar", "percent", "current", "max", "remaining")));
        TABLE.put("create:redstone_power", new Spec("Mode", "create.display_source.redstone_power",
            List.of("number", "progress_bar")));
        TABLE.put("create:time_of_day", new Spec("Cycle", "create.display_source.time",
            List.of("12_hour", "24_hour")));
        TABLE.put("create:list_items", new Spec("Format", "create.display_source.value_list",
            List.of("shortened", "full_number")));
        TABLE.put("create:list_fluids", new Spec("Format", "create.display_source.value_list",
            List.of("shortened", "full_number")));
        // 吞吐量的选项是「统计区间」，键与文案都不同于列表类
        TABLE.put("create:item_throughput", new Spec("interval",
            "create.display_source.item_throughput.interval", List.of("second", "minute", "hour")));
        // 这几个是 ValueListDisplaySource 的子类，共用 Format
        TABLE.put("create:count_items", new Spec("Format", "create.display_source.value_list",
            List.of("shortened", "full_number")));
        TABLE.put("create:count_fluids", new Spec("Format", "create.display_source.value_list",
            List.of("shortened", "full_number")));
        TABLE.put("create:accumulate_items", new Spec("Format", "create.display_source.value_list",
            List.of("shortened", "full_number")));
        TABLE.put("create:item_names", new Spec("Format", "create.display_source.value_list",
            List.of("shortened", "full_number")));

        // ---------------- Simulated ----------------
        // 键名与选项顺序取自各源的 getSelectionKey() / getOptions()
        TABLE.put("simulated:velocity_display", new Spec("VeclotySensorSelection",
            "simulated.display_source.velocity_sensor", List.of("speed")));
        TABLE.put("simulated:gimbal_display", new Spec("GimbalSensorSelection",
            "simulated.display_source.gimbal_sensor", List.of("x_angle", "z_angle")));
        TABLE.put("simulated:optical_sensor_display", new Spec("OpticalSensorSelection",
            "simulated.display_source.optical_sensor", List.of("detected_block", "block_distance")));
        TABLE.put("simulated:laser_sensor_display", new Spec("LaserSensorSelection",
            "simulated.display_source.laser_sensor", List.of("laser_distance")));
        TABLE.put("simulated:altitude_sensor_display", new Spec("AltitudeSensorSelection",
            "simulated.display_source.altitude_sensor", List.of("air_pressure", "height")));
        TABLE.put("simulated:portable_engine_display", new Spec("PortableEngineSelection",
            "simulated.display_source.portable_engine", List.of("current_burn", "total_burn")));
        TABLE.put("simulated:nav_table_display", new Spec("NavTableSelection",
            "simulated.display_source.navigation_table", List.of("distance", "eta_real")));

        // ---------------- Aeronautics ----------------
        TABLE.put("aeronautics:gas_display", new Spec("GasDataSelection",
            "aeronautics.display_source.lifting_gas", List.of("volume", "total_lift")));
    }

    private SourceOptions() {
    }

    public static Spec specFor(final String sourceId) {
        if (sourceId == null) {
            return null;
        }
        final Spec known = TABLE.get(sourceId);
        if (known != null) {
            return known;
        }
        final Spec cached = DETECTED.get(sourceId);
        if (cached != null) {
            return cached;
        }
        final Spec detected = detect(sourceId);
        if (detected != null) {
            DETECTED.put(sourceId, detected);
        }
        return detected;
    }

    /**
     * 反射探测没进表的第三方数值型源。
     *
     * <p>例如 {@code AbstractNumericDisplaysource} 的子类暴露
     * {@code getSelectionKey()}（写进 sourceConfig 的键）与 {@code getOptions()}（选项文字）。
     */
    private static Spec detect(final String sourceId) {
        try {
            final DisplaySource source = DisplaySource.get(ResourceLocation.tryParse(sourceId));
            if (source == null) {
                return null;
            }
            final java.lang.reflect.Method keyMethod = findMethod(source.getClass(), "getSelectionKey");
            final java.lang.reflect.Method optionsMethod = findMethod(source.getClass(), "getOptions");
            if (keyMethod == null || optionsMethod == null) {
                return null;
            }
            keyMethod.setAccessible(true);
            optionsMethod.setAccessible(true);
            final Object key = keyMethod.invoke(source);
            final Object options = optionsMethod.invoke(source);
            if (!(key instanceof final String selectionKey) || !(options instanceof final List<?> list) || list.isEmpty()) {
                return null;
            }
            final List<String> texts = new ArrayList<>();
            for (final Object option : list) {
                texts.add(option instanceof final Component component
                    ? component.getString()
                    : String.valueOf(option));
            }
            return new Spec(selectionKey, LITERAL_MARKER, texts);
        } catch (final Throwable throwable) {
            return null;
        }
    }

    private static java.lang.reflect.Method findMethod(final Class<?> type, final String name) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                return current.getDeclaredMethod(name);
            } catch (final NoSuchMethodException ignored) {
                // 往上找
            }
        }
        return null;
    }

    /** 把「选项索引 + 文案」编码成单个字符串，便于塞进一个网络字段。 */
    public static String encode(final String sourceId, final int index) {
        final Spec spec = specFor(sourceId);
        if (spec == null) {
            return "";
        }
        final StringBuilder builder = new StringBuilder();
        builder.append(Math.floorMod(index, spec.options().size()));
        builder.append('|').append(spec.langRoot());
        for (final String option : spec.options()) {
            builder.append('|').append(option);
        }
        return builder.toString();
    }

    /** 解析 {@link #encode} 的结果：下标 0 = 当前索引，1 = 文案前缀，其余为选项 key。 */
    public static List<String> decode(final String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return List.of();
        }
        final List<String> parts = new ArrayList<>();
        for (final String part : encoded.split("\\|", -1)) {
            parts.add(part);
        }
        return parts;
    }
}
