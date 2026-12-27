package nox.sound.pdv;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.Intent;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.text.style.*;
import android.util.*;
import android.view.*;
import android.view.View.*;
import android.view.animation.*;
import android.webkit.*;
import android.widget.*;
import androidx.activity.*;
import androidx.annotation.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.exifinterface.*;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.runtime.*;
import androidx.media.*;
import androidx.media3.common.*;
import androidx.media3.container.*;
import androidx.media3.database.*;
import androidx.media3.datasource.*;
import androidx.media3.datasource.okhttp.*;
import androidx.media3.decoder.*;
import androidx.media3.exoplayer.*;
import androidx.media3.extractor.*;
import androidx.media3.session.*;
import androidx.vectordrawable.*;
import androidx.vectordrawable.animated.*;
import com.bumptech.glide.*;
import com.bumptech.glide.disklrucache.*;
import com.bumptech.glide.gifdecoder.*;
import com.tencent.mmkv.*;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.regex.*;
import nox.sound.pdv.databinding.*;
import org.json.*;

public class SettingActivity extends AppCompatActivity {
	
	private SettingBinding binding;
	
	private Intent intent = new Intent();
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
		binding = SettingBinding.inflate(getLayoutInflater());
		setContentView(binding.getRoot());
		initialize(_savedInstanceState);
		initializeLogic();
	}
	
	private void initialize(Bundle _savedInstanceState) {
	}
	
	private void initializeLogic() {
		final nox.sound.pdv.SettingHelper settingHelper = new nox.sound.pdv.SettingHelper(this);
		settingHelper.attach();
		
		getWindow().getDecorView().addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
			@Override
			public void onViewAttachedToWindow(android.view.View v) {
				settingHelper.refreshUI();
			}
			
			@Override
			public void onViewDetachedFromWindow(android.view.View v) {
				settingHelper.detach();
			}
		});
		
	}
	
}