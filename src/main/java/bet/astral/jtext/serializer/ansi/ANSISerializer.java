package bet.astral.jtext.serializer.ansi;

import bet.astral.jtext.color.ColorLike;
import bet.astral.jtext.color.GradientColor;
import bet.astral.jtext.color.InheritedColor;
import bet.astral.jtext.color.simple.Color;
import bet.astral.jtext.color.simple.HSLColor;
import bet.astral.jtext.color.simple.HSVColor;
import bet.astral.jtext.component.Component;
import bet.astral.jtext.component.ComponentLike;
import bet.astral.jtext.component.lang.LangComponent;
import bet.astral.jtext.lang.LangHandler;
import bet.astral.jtext.serializer.Serializer;
import bet.astral.jtext.style.Style;
import bet.astral.jtext.utils.TriState;

import java.util.ArrayList;
import java.util.List;

public class ANSISerializer implements Serializer<String, Component> {
    private final LangHandler langHandler;

    public ANSISerializer() {
        this.langHandler = new LangHandler.LangHandlerImpl();
    }

    public ANSISerializer(LangHandler langHandler) {
        this.langHandler = langHandler;
    }

    @Override
    public String serialize(Component component) {
        return serialize(component, finalColor(component.getColor()), finalColor(component.getBackgroundColor()), component.getStyle());
    }

    public boolean orElseTri(TriState value, TriState defaultValue) {
        if (value == TriState.NOT_SET) {
            return defaultValue.getBoolOrElse(false);
        }
        return value.getBoolOrElse(false);
    }

    public <V, T extends V> V orElse(V value, T defaultValue) {
        return value != null ? value : defaultValue;
    }

    public Color finalColor(ColorLike colorLike) {
        if (colorLike instanceof Color) {
            return (Color) colorLike;
        } else if (colorLike instanceof InheritedColor) {
            return null;
        } else if (colorLike instanceof HSVColor hsvColor) {
            return hsvColor.toRGBColor();
        } else if (colorLike instanceof HSLColor hslColor) {
            return hslColor.toRGBColor();
        } else if (colorLike instanceof GradientColor gradientColor) {
            Color[] colors = gradientColor.getColors();
            return colors.length > 0 ? colors[0] : null;
        }
        return null;
    }

    private Color interpolate(Color start, Color end, float ratio) {
        int r = (int) (start.getRed() + (end.getRed() - start.getRed()) * ratio);
        int g = (int) (start.getGreen() + (end.getGreen() - start.getGreen()) * ratio);
        int b = (int) (start.getBlue() + (end.getBlue() - start.getBlue()) * ratio);
        return new Color(r, g, b);
    }

    private Color[] buildSmartGradient(Color[] stops, int length) {
        if (stops.length < 2 || length <= 1) return stops;

        Color[] result = new Color[length];
        int segments = stops.length - 1;
        int baseCharsPerSegment = length / segments;
        int remainder = length % segments;

        int index = 0;
        for (int s = 0; s < segments; s++) {
            Color start = stops[s];
            Color end = stops[s + 1];

            int steps = baseCharsPerSegment + (s < remainder ? 1 : 0);

            for (int i = 0; i < steps; i++) {
                float ratio = (steps == 1) ? 0f : i / (float)(steps - 1);
                result[index++] = interpolate(start, end, ratio);
            }
        }

        // If rounding left gaps, fill with the last color
        while (index < length) {
            result[index++] = stops[stops.length - 1];
        }

        return result;
    }

    public String serialize(Component component, Color backupColor, Color backupBackgroundColor, Style backupStyle) {
        ColorLike componentColorLike = orElse(component.getColor(), backupColor);
        ColorLike componentBackgroundLike = orElse(component.getBackgroundColor(), backupBackgroundColor);

        Color backgroundColor = finalColor(componentBackgroundLike);
        Style style = component.getStyle();
        Style jointStyle = new Style(style, backupStyle);

        boolean bold = jointStyle.isBold();
        boolean overline = jointStyle.isOverline();
        boolean strike = jointStyle.isStrikethrough();
        boolean underlined = jointStyle.isUnderlined();

        // Handle LangComponent value
        String value;
        if (component instanceof LangComponent langComponent) {
            if (langHandler == null) {
                value = langComponent.getValue();
            } else {
                // Use finalColor() to safely get Color or null:
                Color fgColor = finalColor(componentColorLike);
                return serialize(
                        langHandler.translate(
                                langComponent.getLanguage(),
                                langComponent.getTranslationKey(),
                                langComponent.getPlaceholders()
                        ),
                        fgColor,
                        backgroundColor,
                        style
                );
            }
        } else {
            value = component.getValue();
        }

        if (value == null) {
            value = "";
        }

        StringBuilder builder = new StringBuilder();

        // Handle GradientColor
        if (componentColorLike instanceof GradientColor gradientColor) {
            Color[] fgColors;
            if (gradientColor.getType() == GradientColor.GradientType.MATCH_NEXT_COLOR) {
                fgColors = buildSmartGradient(gradientColor.getColors(), value.length());
            } else {
                fgColors = buildSmartGradient(gradientColor.getColors(), value.length()); // **Always build gradient for FG as well**
            }

            // Prepare background colors array (force building smooth gradient always for background)
            Color[] bgColors;
            if (componentBackgroundLike instanceof GradientColor bgGradient) {
                bgColors = buildSmartGradient(bgGradient.getColors(), value.length());  // **Fixed: always build gradient array**
            } else {
                // Single background color repeated
                bgColors = new Color[] { backgroundColor };
            }

            int length = value.length();
            for (int i = 0; i < length; i++) {
                Color charFgColor = fgColors[i % fgColors.length];
                Color charBgColor = bgColors.length > 1 ? bgColors[i % bgColors.length] : bgColors[0];

                builder.append(ANSIHelper.convertColorToANSIForeground(charFgColor));
                if (charBgColor != null) {
                    builder.append(ANSIHelper.convertColorToANSIBackground(charBgColor));
                }
                if (bold) builder.append(ANSIHelper.BOLD);
                if (overline) builder.append(ANSIHelper.OVERLINE);
                if (strike) builder.append(ANSIHelper.STRIKETHROUGH);
                if (underlined) builder.append(ANSIHelper.UNDERLINE);

                builder.append(value.charAt(i));
                builder.append(ANSIHelper.RESET_FORMAT);
            }
        } else {
            // Non-gradient color handling
            if (componentColorLike instanceof Color color) {
                builder.append(ANSIHelper.convertColorToANSIForeground(color));
            }
            if (backgroundColor != null) {
                builder.append(ANSIHelper.convertColorToANSIBackground(backgroundColor));
            }
            if (bold) builder.append(ANSIHelper.BOLD);
            if (overline) builder.append(ANSIHelper.OVERLINE);
            if (strike) builder.append(ANSIHelper.STRIKETHROUGH);
            if (underlined) builder.append(ANSIHelper.UNDERLINE);

            builder.append(value);
            builder.append(ANSIHelper.RESET_FORMAT);
        }

        // Add children recursively
        builder.append(serializeChildren(component.getChildren(), finalColor(componentColorLike), backgroundColor, jointStyle));

        return builder.toString();
    }

    private String serializeChildren(List<Component> children, Color color, Color backgroundColor, Style style) {
        StringBuilder returnValue = new StringBuilder();
        for (Component child : children){
            returnValue.append(serialize(child, color, backgroundColor, style));
        }
        return returnValue.toString();
    }

    @Override
    public Component deserialize(String s) {
        List<ComponentLike> components = new ArrayList<>();
        Style currentStyle = new Style();
        Color currentColor = null;
        Color currentBackground = null;

        StringBuilder buffer = new StringBuilder();
        int i = 0;

        while (i < s.length()) {
            if (s.charAt(i) == '\u001B' && i + 1 < s.length() && s.charAt(i + 1) == '[') {
                if (!buffer.isEmpty()) {
                    components.add(Component.text(buffer.toString(), currentColor, currentBackground, currentStyle));
                    buffer.setLength(0);
                }

                int end = s.indexOf('m', i);
                if (end == -1) break;

                String ansiCode = s.substring(i, end + 1);
                i = end + 1;

                if (ansiCode.equals(ANSIHelper.BOLD)) {
                    currentStyle = currentStyle.toBuilder().setBold(true).build();
                } else if (ansiCode.equals(ANSIHelper.BOLD_RESET)) {
                    currentStyle = currentStyle.toBuilder().setBold(false).build();
                } else if (ansiCode.equals(ANSIHelper.UNDERLINE)) {
                    currentStyle = currentStyle.toBuilder().setUnderlined(true).build();
                } else if (ansiCode.equals(ANSIHelper.UNDERLINE_RESET)) {
                    currentStyle = currentStyle.toBuilder().setUnderlined(false).build();
                } else if (ansiCode.equals(ANSIHelper.STRIKETHROUGH)) {
                    currentStyle = currentStyle.toBuilder().setStrikethrough(true).build();
                } else if (ansiCode.equals(ANSIHelper.STRIKETHROUGH_RESET)) {
                    currentStyle = currentStyle.toBuilder().setStrikethrough(false).build();
                } else if (ansiCode.equals(ANSIHelper.OVERLINE)) {
                    currentStyle = currentStyle.toBuilder().setOverline(true).build();
                } else if (ansiCode.equals(ANSIHelper.OVERLINE_RESET)) {
                    currentStyle = currentStyle.toBuilder().setOverline(false).build();
                } else if (ansiCode.equals(ANSIHelper.RESET_FORMAT)) {
                    currentStyle = new Style();
                    currentColor = null;
                    currentBackground = null;
                } else if (ANSIHelper.isForegroundColor(ansiCode)) {
                    currentColor = ANSIHelper.foregroundToColor(ansiCode);
                } else if (ANSIHelper.isBackgroundColor(ansiCode)) {
                    currentBackground = ANSIHelper.backgroundToColor(ansiCode);
                }

            } else {
                buffer.append(s.charAt(i));
                i++;
            }
        }

        if (!buffer.isEmpty()) {
            components.add(Component.text(buffer.toString(), currentColor, currentBackground, currentStyle));
        }

        return Component.combine(components);
    }


    @Override
    public LangHandler getLangHandler() {
        return langHandler;
    }

    public void println(Component component){
        System.out.println(serialize(component));
    }
    public void print(Component component){
        System.out.print(serialize(component));
    }
}
