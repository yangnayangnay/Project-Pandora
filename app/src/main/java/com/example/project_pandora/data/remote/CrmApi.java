package com.example.project_pandora.data.remote;
import com.example.project_pandora.core.network.ApiResponse;
import io.reactivex.rxjava3.core.Observable;
import retrofit2.http.*;
import java.util.Map;
import okhttp3.*;
public interface CrmApi {
    @GET Observable<ApiResponse<Object>> get(@Url String path);
    @POST Observable<ApiResponse<Object>> create(@Url String path,@Body Map<String,Object> data);
    @PUT Observable<ApiResponse<Object>> update(@Url String path,@Body Map<String,Object> data);
    @Multipart @POST Observable<ApiResponse<Object>> upload(@Url String path,@Part MultipartBody.Part file);
    @Streaming @GET Observable<ResponseBody> download(@Url String path);
    @Streaming @GET Observable<retrofit2.Response<ResponseBody>> downloadOrderWorkbook(@Url String path);
}
