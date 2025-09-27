package com.example.myweather.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myweather.R;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

//  第四页，个人记录
public class FragmentD extends Fragment {

    private RecyclerView rvPhotos;
    private PhotoAdapter adapter;
    private List<Bitmap> photoList = new ArrayList<>();     // 存储拍好的照片
    private static final int REQUEST_CAMERA = 100;      // 相机请求码
    private Uri photoUri;   // 照片保存的路径

    private static final int REQUEST_CAMERA_PERMISSION = 100;   // 相机权限请求码

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view =  inflater.inflate(R.layout.fragment_d,container,false);

        rvPhotos = view.findViewById(R.id.rv_photos);
        Button btnTakePhoto = view.findViewById(R.id.btn_take_photo);
        //  初始化RecyclerView（纵向列表，新照片添加在顶部）
        LinearLayoutManager layoutManager = new LinearLayoutManager(getContext());
        layoutManager.setStackFromEnd(false);   // 设置从顶部开始显示
        rvPhotos.setLayoutManager(layoutManager);
        adapter = new PhotoAdapter(photoList);
        rvPhotos.setAdapter(adapter);
        //  拍照按钮点击事件：先申请权限，再启动拍照流程
        btnTakePhoto.setOnClickListener(v->{
            requestCameraPermission();
        });
        return view;
    }

    //  动态申请相机权限,启动相机前调用
    private void requestCameraPermission(){
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED){
            //  申请权限
            requestPermissions(new String[]{Manifest.permission.CAMERA},REQUEST_CAMERA_PERMISSION);
        }else{
            //  已有权限
            startCamera();
        }
    }
    //  处理权限申请结果
    @Override
    public void onRequestPermissionsResult(int requestCode,@Nullable String[] permissions,@NonNull int[] grantResults){
        if (requestCode == REQUEST_CAMERA_PERMISSION){
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED){
                //  权限通过，启动相机
                startCamera();
            }else{
                //  权限被拒绝,提示用户
                Toast.makeText(requireContext(),"需要相机权限才能拍照",Toast.LENGTH_SHORT).show();
                //  处理权限被拒绝的情况
            }
        }
    }
    // 启动相机拍照
    private void startCamera(){
        //  创建临时文件保存照片
        File photoFile = createPhotoFile();
        if (photoFile != null){
            //  通过FileProvider创建uri
            photoUri = FileProvider.getUriForFile(requireContext(),requireContext().
                    getPackageName()+".fileprovider",photoFile);
            //  启动相机
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT,photoUri);
            startActivityForResult(intent,REQUEST_CAMERA);
        }
    }
    //  创建保存照片的文件
    private File createPhotoFile(){
        String fileName = "photo_" + System.currentTimeMillis();
        File storageDir = requireContext().getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        try {
            return File.createTempFile(fileName,".jpg",storageDir);
        }catch (IOException e){
            e.printStackTrace();
            return null;
        }
    }
    // 处理拍照结果，添加到列表顶部
    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (requestCode == REQUEST_CAMERA && resultCode == Activity.RESULT_OK){
            try {
                //  从Uri获取照片并转成Bitmap
                Bitmap bitmap = BitmapFactory.decodeStream(requireContext().getContentResolver().openInputStream(photoUri));
                //  将新照片添加到列表顶部
                photoList.add(0,bitmap);    // 索引为零的位置即顶部
                adapter.notifyItemInserted(0);      // 通知列表插入新项
                rvPhotos.scrollToPosition(0);   // 滚动到顶部显示新项
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }
        }
    }
    // 照片适配器
    class PhotoAdapter extends RecyclerView.Adapter<PhotoAdapter.ViewHolder>{
        private List<Bitmap> mList;
        public PhotoAdapter(List<Bitmap> list){
            mList = list;
        }
        @Nullable
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_photo,parent,false);
            return new ViewHolder(view);
        }
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            holder.ivPhoto.setImageBitmap(mList.get(position));
        }
        @Override
        public int getItemCount() {
            return mList.size();
        }
        class ViewHolder extends RecyclerView.ViewHolder{
            ImageView ivPhoto;
            public ViewHolder(@Nullable View itemView){
                super(itemView);
                ivPhoto = itemView.findViewById(R.id.iv_item_photo);
            }
        }
    }

}
