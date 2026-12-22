package com.example.project_pandora.ui.crm;

import android.os.Handler;
import android.os.Looper;
import com.example.project_pandora.data.remote.CrmApi;
import com.google.gson.Gson;
import io.reactivex.rxjava3.disposables.SerialDisposable;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.schedulers.Schedulers;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Foreground-only, bounded refresh shared by contract list and detail. Never edits drafts. */
final class CrmContractRefresh {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final SerialDisposable request=new SerialDisposable();
    private final Gson gson=new Gson();
    private int generation;
    void stop(){generation++;handler.removeCallbacksAndMessages(null);request.set(null);}
    void start(CrmApi api,String path,Object initial,Consumer<Object> changed,Consumer<Integer> failed){
        stop();int current=generation;
        String[] snapshot={gson.toJson(initial)};
        Runnable refresh=new Runnable(){public void run(){
            if(current!=generation)return;
            request.set(api.get(path).subscribeOn(Schedulers.io()).timeout(10,TimeUnit.SECONDS)
                .observeOn(AndroidSchedulers.mainThread()).subscribe(response->{
                    if(current!=generation)return;
                    if(response.isSuccess()){
                        Object fresh=CrmData.normalize(response.getData());String json=gson.toJson(fresh);
                        if(!json.equals(snapshot[0])){snapshot[0]=json;changed.accept(fresh);}
                    }else {snapshot[0]=null;failed.accept(response.getCode());}
                    handler.postDelayed(this,15000);
                },error->{if(current!=generation)return;snapshot[0]=null;failed.accept(error instanceof retrofit2.HttpException?((retrofit2.HttpException)error).code():0);handler.postDelayed(this,15000);}));
        }};
        handler.postDelayed(refresh,15000);
    }
}
