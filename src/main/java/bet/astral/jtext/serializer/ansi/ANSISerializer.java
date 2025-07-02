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
            return gradientColor.getNextColor();
        }
        return null;
    }

    public String serialize(Component component, Color backupColor, Color backupBackgroundColor, Style backupStyle) {
        Color color = finalColor(orElse(component.getColor(), backupColor));
        Color backgroundColor = finalColor(orElse(component.getBackgroundColor(), backupBackgroundColor));
        Style style = component.getStyle();
        Style jointStyle = new Style(style, backupStyle);

        boolean bold = jointStyle.isBold();
        boolean overline = jointStyle.isOverline();
        boolean strike = jointStyle.isStrikethrough();
        boolean underlined = jointStyle.isUnderlined();

        StringBuilder attributes = new StringBuilder();
        if (color != null) {
            attributes.append(ANSIHelper.convertColorToANSIForeground(color));
        }
        if (backgroundColor != null) {
            attributes.append(ANSIHelper.convertColorToANSIBackground(backgroundColor));
        }
        if (bold) {
            attributes.append(ANSIHelper.BOLD);
        }
        if (overline) {
            attributes.append(ANSIHelper.OVERLINE);
        }
        if (strike) {
            attributes.append(ANSIHelper.STRIKETHROUGH);
        }
        if (underlined) {
            attributes.append(ANSIHelper.UNDERLINE);
        }

        String returnValue;
        if (component instanceof LangComponent langComponent) {
            if (langHandler == null) {
                returnValue = langComponent.getValue();
            } else {
                returnValue = serialize(langHandler.translate(langComponent.getLanguage(), langComponent.getTranslationKey(), langComponent.getPlaceholders()),
                        color,
                        backgroundColor,
                        style);

            }
        } else{
            returnValue = component.getValue();
        }

        if (returnValue == null){
            return "";
        }
        returnValue = attributes + returnValue;
        return returnValue + serializeChildren(component.getChildren(), color, backgroundColor, jointStyle) + ANSIHelper.RESET_FORMAT;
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
