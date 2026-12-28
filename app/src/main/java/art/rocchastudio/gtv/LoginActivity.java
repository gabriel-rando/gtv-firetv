package art.rocchastudio.gtv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONObject;

public class LoginActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Xtream saved = Xtream.load(this);
        if (saved != null && !getIntent().getBooleanExtra("edit", false)) {
            open();
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 27), 0, Ui.dp(this, 27));

        EditText server = Ui.input(this, "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText user = Ui.input(this, "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        EditText pass = Ui.input(this, "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (saved != null) {
            server.setText(saved.server);
            user.setText(saved.user);
            pass.setText(saved.pass);
        }
        Button connect = Ui.button(this, "Conectar conta");
        TextView status = Ui.text(this, "", 16);

        box.addView(Ui.text(this, "Randotv  •  Conecte sua conta", 26));
        box.addView(Ui.text(this, "Servidor (endereço completo do provedor)", 14));
        box.addView(server, -1, -2);
        box.addView(Ui.text(this, "Usuário", 14));
        box.addView(user, -1, -2);
        box.addView(Ui.text(this, "Senha", 14));
        box.addView(pass, -1, -2);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-1, -2);
        gap.topMargin = Ui.dp(this, 16);
        box.addView(connect, gap);
        box.addView(status);
        LinearLayout center = new LinearLayout(this);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.addView(box, Ui.dp(this, 560), -2);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(center);
        scroll.setBackgroundColor(0xFF060912);
        setContentView(scroll);

        connect.setOnClickListener(v -> {
            Xtream x = new Xtream(server.getText().toString(), user.getText().toString(), pass.getText().toString());
            connect.setEnabled(false);
            status.setText("Conectando...");
            new Thread(() -> {
                String error = null;
                try {
                    JSONObject info = new JSONObject(Xtream.get(x.api(""))).getJSONObject("user_info");
                    if (info.optInt("auth", 0) != 1) error = "Usuário ou senha inválidos.";
                } catch (Exception e) {
                    error = "Não foi possível conectar. Confira o servidor e a internet.";
                }
                String result = error;
                runOnUiThread(() -> {
                    connect.setEnabled(true);
                    if (isDestroyed()) return;
                    if (result != null) {
                        status.setText(result);
                        return;
                    }
                    x.save(this);
                    open();
                });
            }).start();
        });
    }

    private void open() {
        startActivity(new Intent(this, BrowseActivity.class));
        finish();
    }
}
