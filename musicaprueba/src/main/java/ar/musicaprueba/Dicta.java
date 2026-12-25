package ar.musicaprueba;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.Collections;

/** Un dictado de mentira: contesta la frase que se le dejó preparada. */
public final class Dicta extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences d = getSharedPreferences("dicta", MODE_PRIVATE);
        String f = getIntent().getStringExtra("frase");
        if (f != null) d.edit().putString("frase", f).commit();
        else setResult(RESULT_OK, new Intent().putStringArrayListExtra("android.speech.extra.RESULTS", new ArrayList<>(Collections.singletonList(d.getString("frase", "")))));
        finish();
    }
}
