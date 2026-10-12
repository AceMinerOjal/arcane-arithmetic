package calc.app;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;

import calc.engine.Engine;
import calc.engine.Environment;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Environment env = new Environment();
        String result = Engine.calculate("(1/3)+(1/6)", env).toDecimal() == 0.5
                ? "engine link OK"
                : "engine link FAILED";

        TextView tv = new TextView(this);
        tv.setText(result);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(28);
        tv.setPadding(48, 48, 48, 48);
        setContentView(tv);
    }
}