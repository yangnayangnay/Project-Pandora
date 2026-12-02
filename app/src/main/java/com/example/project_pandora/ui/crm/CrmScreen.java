package com.example.project_pandora.ui.crm;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.core.view.*;
import androidx.core.content.ContextCompat;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.PandoraActivity;
import com.example.project_pandora.core.network.NetworkClient;
import com.example.project_pandora.core.network.ApiResponse;
import com.example.project_pandora.data.remote.CrmApi;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.appbar.MaterialToolbar;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.schedulers.Schedulers;
import java.util.concurrent.TimeUnit;

abstract class CrmScreen extends PandoraActivity {
    private int readingY;
    private String pendingSelection,queuedSelection;private android.content.Intent queuedResult;
    private final java.util.Map<String,java.util.function.Consumer<android.content.Intent>> selectionHandlers=new java.util.HashMap<>();
    private final androidx.activity.result.ActivityResultLauncher<android.content.Intent> selectionLauncher=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),result->{if(result.getResultCode()==RESULT_OK&&result.getData()!=null&&pendingSelection!=null){queuedSelection=pendingSelection;queuedResult=result.getData();deliverSelection();}pendingSelection=null;});
    protected void observeSelection(String key,java.util.function.Consumer<android.content.Intent> handler){selectionHandlers.put(key,handler);body.post(this::deliverSelection);}
    private void deliverSelection(){if(queuedResult!=null&&selectionHandlers.containsKey(queuedSelection)){var data=queuedResult;var key=queuedSelection;queuedResult=null;queuedSelection=null;selectionHandlers.get(key).accept(data);}}
    protected void pick(String key,android.content.Intent intent){pendingSelection=key;selectionLauncher.launch(intent);}
    protected LinearLayout body,controls;protected TextView status;protected MaterialToolbar toolbar;
    protected CrmApi api;protected final CompositeDisposable requests=new CompositeDisposable();
    @Override protected void onCreate(Bundle state){super.onCreate(state);setContentView(R.layout.activity_crm);
        if(state!=null){readingY=state.getInt("crm_reading_y");pendingSelection=state.getString("crm_pending_selection");queuedSelection=state.getString("crm_queued_selection");queuedResult=state.getParcelable("crm_queued_result");}
        body=findViewById(R.id.crmBody);controls=findViewById(R.id.crmControls);status=findViewById(R.id.crmStatus);toolbar=findViewById(R.id.crmToolbar);
        toolbar.setNavigationContentDescription(R.string.crm_back);toolbar.setNavigationOnClickListener(v->getOnBackPressedDispatcher().onBackPressed());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.crmRoot),(view,insets)->{var bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());view.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
        com.example.project_pandora.ui.widget.CompanyBackgrounds.bind(findViewById(R.id.crmRoot),com.example.project_pandora.ui.widget.CompanyBackgrounds.Scene.COMPANY);
        api=NetworkClient.getInstance(this).createService(CrmApi.class);
    }
    protected int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    protected MaterialButton button(int label,Runnable action){MaterialButton button=com.example.project_pandora.ui.widget.ActionButtons.create(this,label);button.setOnClickListener(v->{body.clearFocus();WindowCompat.getInsetsController(getWindow(),body).hide(WindowInsetsCompat.Type.ime());action.run();});return button;}
    protected MaterialButton secondary(int label,Runnable action){return action(com.example.project_pandora.ui.widget.ActionButtons.secondary(this,label),action);}
    protected MaterialButton textAction(int label,Runnable listener){return action(com.example.project_pandora.ui.widget.ActionButtons.text(this,label),listener);}
    private MaterialButton action(MaterialButton button,Runnable listener){button.setOnClickListener(v->{body.clearFocus();WindowCompat.getInsetsController(getWindow(),body).hide(WindowInsetsCompat.Type.ime());listener.run();});return button;}
    protected void restoreReadingPosition(){var scroll=(ScrollView)findViewById(R.id.crmPageScroll);scroll.post(()->scroll.scrollTo(0,readingY));}
    protected void clearReadingPosition(){readingY=0;((ScrollView)findViewById(R.id.crmPageScroll)).scrollTo(0,0);}
    @Override protected void onPause(){readingY=((ScrollView)findViewById(R.id.crmPageScroll)).getScrollY();super.onPause();}
    protected TextView text(String value,boolean heading){TextView view=new TextView(this);view.setTextAppearance(heading?R.style.TextAppearance_Pandora_Section:R.style.TextAppearance_Pandora_Body);view.setTextColor(ContextCompat.getColor(this,R.color.color_text_primary));view.setBackgroundColor(ContextCompat.getColor(this,R.color.color_surface));if(heading){view.setTypeface(view.getTypeface(),android.graphics.Typeface.BOLD);view.setTextSize(16);}view.setText(value);view.setPadding(0,dp(heading?24:8),0,dp(8));body.addView(view,new LinearLayout.LayoutParams(-1,-2));return view;}
    protected void section(int label){text(getString(label),true);}
    protected void sectionAction(int label,int action,Runnable listener){
        sectionControl(label,action==R.string.crm_modify||action==R.string.crm_edit?secondary(action,listener):button(action,listener));
    }
    protected void sectionControl(int label,MaterialButton action){
        LinearLayout row=new com.example.project_pandora.ui.widget.SectionActionRow(this);row.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading=new TextView(this);heading.setTextAppearance(R.style.TextAppearance_Pandora_Section);heading.setTextColor(ContextCompat.getColor(this,R.color.color_text_primary));heading.setText(label);row.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        row.setPadding(0,dp(20),0,dp(8));row.addView(action);body.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    protected View link(String label,Runnable action){return CrmRecordCards.add(this,body,label,action);}
    protected io.reactivex.rxjava3.disposables.Disposable call(Observable<ApiResponse<Object>> request,java.util.function.Consumer<Object> success){return call(request,success,error->{});}
    protected io.reactivex.rxjava3.disposables.Disposable call(Observable<ApiResponse<Object>> request,java.util.function.Consumer<Object> success,java.util.function.Consumer<Throwable> failure){
        status.setText(R.string.crm_loading);
        var disposable=request.subscribeOn(Schedulers.io()).timeout(25,TimeUnit.SECONDS).observeOn(AndroidSchedulers.mainThread()).subscribe(response->{
            if(!response.isSuccess()){int message=CrmLoadPolicy.message(response.getCode());status.setText(message==0?getString(R.string.crm_error,response.getMessage()):getString(message));failure.accept(new IllegalStateException(response.getMessage()));return;}
            status.setText("");success.accept(CrmData.normalize(response.getData()));
        },error->{int message=error instanceof retrofit2.HttpException?CrmLoadPolicy.message(((retrofit2.HttpException)error).code()):0;status.setText(message==0?getString(R.string.crm_error,com.example.project_pandora.core.util.NetworkErrorClassifier.classify(error)):getString(message));failure.accept(error);});
        requests.add(disposable);return disposable;
    }
    protected void open(String kind,long id){startActivity(new android.content.Intent(this,CrmDetailActivity.class).putExtra("kind",kind).putExtra("id",id));}
    @Override protected void onDestroy(){requests.dispose();super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle state){state.putInt("crm_reading_y",((ScrollView)findViewById(R.id.crmPageScroll)).getScrollY());state.putString("crm_pending_selection",pendingSelection);state.putString("crm_queued_selection",queuedSelection);state.putParcelable("crm_queued_result",queuedResult);super.onSaveInstanceState(state);}
}
