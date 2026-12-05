package bet.astral.jtext;

import bet.astral.jtext.color.GradientColor;
import bet.astral.jtext.serializer.ansi.ANSISerializer;
import bet.astral.jtext.color.Colors;
import bet.astral.jtext.color.simple.Color;
import bet.astral.jtext.component.Component;
import bet.astral.jtext.style.Style;
import bet.astral.jtext.utils.TriState;

import java.util.Random;

public class Test {
    public static void main(String[] args) {
        ANSISerializer serializer = new ANSISerializer();

        Component component = Component.empty().color(Colors.YELLOW)
                .append(
                        Component.text("J", Colors.BLUE)
                        .appendText("Text", Colors.AQUA)
                        .appendText("!", Colors.ORANGE)
                        .appendSpace())
                        .appendText("Java text component ")
                        .appendText("LIBRARY", null,
                                Style.builder()
                                        .setUnderlined(TriState.TRUE)
                                        .setBold(TriState.TRUE)
                                        .build()).appendText("!")
                .appendNewLine()
                .appendText(" > ", Colors.ORANGE)
                .appendText("append ").appendText("text component", Colors.AQUA, Style.builder().setUnderlined(TriState.TRUE).build()).appendText(" to console!")
                ;
        serializer.println(component);

        Component s =
                Component.text("  ".repeat(45))
                        .backgroundColor(new GradientColor(GradientColor.GradientType.MATCH_NEXT_COLOR,
                                Colors.RED, Colors.ORANGE, Colors.YELLOW, Colors.GREEN, Colors.AQUA, Colors.BLUE, Colors.INDIGO));

        Random random = new Random(0x606060F6);
        for (int i = 0; i < 10; i++) {
            Component header = Component.empty();
            for (int j = 0; j < 45; j++) {
                header.append(Component.text("  ").backgroundColor(new Color(random.nextInt(255), random.nextInt(255), random.nextInt(255))));
            }
            serializer.println(header);
        }

        System.out.println();
        System.out.println();
        System.out.println();
        String s2 = serializer.serialize(s);
        serializer.println(serializer.deserialize(s2));
    }
}
