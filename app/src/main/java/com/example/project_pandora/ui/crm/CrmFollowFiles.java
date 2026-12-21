package com.example.project_pandora.ui.crm;

import android.content.ContentResolver;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.widget.LinearLayout;
import com.example.project_pandora.R;
import com.example.project_pandora.core.network.ApiResponse;
import com.google.gson.Gson;
import io.reactivex.rxjava3.core.Observable;
import java.io.*;
import java.util.*;
import okhttp3.*;

final class CrmFollowFiles {
    private final CrmScreen screen;
    private final LinearLayout list;
    private final ArrayList<Uri> selected=new ArrayList<>();

    CrmFollowFiles(CrmScreen screen,List<Uri> restored){
        this.screen=screen;
        list=new LinearLayout(screen);
        list.setOrientation(LinearLayout.VERTICAL);
        if(restored!=null)add(restored);
    }
    void attach(Runnable choose){
        screen.text(screen.getString(R.string.cf_saved_attach),false);
        screen.body.addView(screen.secondary(R.string.cf_attach,choose),new LinearLayout.LayoutParams(-1,-2));
        screen.body.addView(list,new LinearLayout.LayoutParams(-1,-2));
    }
    void add(List<Uri> values){
        for(var uri:values)if(ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())&&!selected.contains(uri))
            selected.add(uri);
        render();
    }
    ArrayList<Uri> snapshot(){return new ArrayList<>(selected);}
    boolean empty(){return selected.isEmpty();}

    private String filename(Uri uri){
        try(var cursor=screen.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst()&&!cursor.isNull(0))return cursor.getString(0);
        }catch(RuntimeException ignored){}
        return Objects.toString(uri.getLastPathSegment(),"attachment");
    }
    private void render(){
        list.removeAllViews();
        for(var uri:selected){
            var remove=screen.textAction(R.string.ca_remove,()->{selected.remove(uri);render();});
            remove.setText(screen.getString(R.string.ca_file_remove,filename(uri)));
            remove.setSingleLine(false);
            remove.setMaxLines(Integer.MAX_VALUE);
            list.addView(remove,new LinearLayout.LayoutParams(-1,-2));
        }
    }
    Observable<ApiResponse<Object>> submit(String path,Map<String,Object> payload){
        var files=snapshot();
        var json=RequestBody.create(MediaType.parse("application/json; charset=utf-8"),new Gson().toJson(payload));
        return Observable.fromCallable(()->parts(files)).flatMap(parts->screen.api.followWithFiles(path,json,parts));
    }
    private List<MultipartBody.Part> parts(List<Uri> files) throws IOException {
        var parts=new ArrayList<MultipartBody.Part>();
        byte[] chunk=new byte[8192];
        int remaining=5*1024*1024;
        for(var uri:files){
            try(var input=screen.getContentResolver().openInputStream(uri);var output=new ByteArrayOutputStream()){
                if(input==null)throw new IOException();
                for(int count;(count=input.read(chunk))!=-1;){
                    if((remaining-=count)<0)throw new IOException();
                    output.write(chunk,0,count);
                }
                if(output.size()==0)throw new IOException();
                var body=RequestBody.create(MediaType.parse("application/octet-stream"),output.toByteArray());
                parts.add(MultipartBody.Part.createFormData("file",filename(uri),body));
            }catch(IOException|SecurityException e){
                throw new IllegalArgumentException(screen.getString(R.string.ca_bad_file),e);
            }
        }
        return parts;
    }
}
