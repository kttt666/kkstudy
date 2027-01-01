package cn.practice.light;

import android.app.Activity;
import android.graphics.Rect;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;
import org.json.*;

// 只识别当前可见的一道原生练习，无法定位控件时保留参考答案。
final class NativeQuestion {
    private final List<TextView> fields=new ArrayList<>();
    private final List<CompoundButton> choices=new ArrayList<>();
    private final StringBuilder prompt=new StringBuilder();
    private boolean blocked;
    private final Rect image=new Rect();
    private int visited;
    private JSONObject question;

    private void collect(View view){
        if(blocked || view==null || !view.isShown() || view.getAlpha()==0 || !view.getGlobalVisibleRect(new Rect()))return;
        if(++visited>450 || view instanceof android.webkit.WebView){blocked=true;return;}
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount() && !blocked;i++)collect(group.getChildAt(i));
            return;
        }
        float density=view.getResources().getDisplayMetrics().density;
        if(view instanceof ImageView && !(view instanceof ImageButton) && view.getWidth()>density*110 &&
                view.getHeight()>density*68 && ((ImageView)view).getDrawable()!=null){
            Rect visible=new Rect();
            if(view.getGlobalVisibleRect(visible))image.union(visible);
        }
        if(!(view instanceof TextView))return;
        TextView text=(TextView)view;
        if(text.getTransformationMethod() instanceof PasswordTransformationMethod){blocked=true;return;}
        if(text instanceof EditText){
            int type=text.getInputType();
            int variation=type&InputType.TYPE_MASK_VARIATION;
            String hint=String.valueOf(text.getHint());
            if(!text.isEnabled() || (type&InputType.TYPE_MASK_CLASS)!=InputType.TYPE_CLASS_TEXT ||
                variation!=InputType.TYPE_TEXT_VARIATION_NORMAL || hint.matches("(?i).*(搜索|评论|验证码|账号|邮箱|密码|search|password|email).*")){
                blocked=true;return;
            }
            fields.add(text);
            prompt.append(" ____ ");
        }else if(text instanceof RadioButton || text instanceof CheckBox){
            if(!text.isEnabled() || text.getText().toString().trim().isEmpty()){blocked=true;return;}
            choices.add((CompoundButton)text);
        }else if(!(text instanceof Button) && text.length()>0){
            prompt.append(text.getText()).append('\n');
            if(prompt.length()>6000)blocked=true;
        }
    }

    static NativeQuestion read(Activity page) throws JSONException {
        NativeQuestion result=new NativeQuestion();
        result.collect(page.findViewById(android.R.id.content));
        String text=result.prompt.toString().trim();
        if(result.blocked || text.matches("(?is).*(考试|交卷|倒计时|登录|验证码|支付|password|sign in).*") ||
            !text.matches("(?is).*(单选|多选|判断|简答|填空|练习|[?？]|\\b(quiz|exercise|choose|fill in|complete the)\\b).*"))return null;
        boolean choice=!result.choices.isEmpty();
        int count=choice?result.choices.size():result.fields.size();
        boolean reference=count==0;
        if(reference && result.image.isEmpty() && !text.matches("(?is).*(单选题|多选题|判断题|简答题|[?？]).*"))return null;
        if(reference)count=1;
        if(count>26 || (choice && (!result.fields.isEmpty() || count<2)))return null;
        String kind=count==1?"简答":"填空";
        JSONArray options=new JSONArray(),values=new JSONArray();
        boolean filled=false;
        if(choice){
            CompoundButton first=result.choices.get(0);
            boolean radio=first instanceof RadioButton;
            if(radio && (!(first.getParent() instanceof RadioGroup) ||
                ((RadioGroup)first.getParent()).getChildCount()!=count))return null;
            if(!radio && !text.matches("(?is).*(多选|select all|multiple answers).*"))return null;
            kind=radio?(count==2 && text.matches("(?s).*(判断|是非).*")?"判断":"单选"):"多选";
            for(CompoundButton item:result.choices){
                if(item.getParent()!=first.getParent() || radio!=(item instanceof RadioButton))return null;
                values.put(item.isChecked());
                filled|=item.isChecked();
                options.put((char)('A'+options.length())+"："+item.getText());
            }
        }else{
            if(count>1 && !text.matches("(?is).*(填空|blanks?|fill in|complete the).*"))return null;
            for(TextView field:result.fields){
                values.put(field.getText().toString());
                filled|=field.length()>0;
            }
        }
        result.question=new JSONObject().put("kind",kind).put("text",text).put("count",count)
            .put("options",options).put("filled",filled).put("image",!result.image.isEmpty()).put("reference",reference)
            .put("key",new JSONArray().put(kind).put(text).put(options).put(values).toString());
        if(!result.image.isEmpty()){
            View decor=page.getWindow().getDecorView();
            result.question.put("top",(double)result.image.top/decor.getHeight())
                .put("bottom",(double)result.image.bottom/decor.getHeight())
                .put("left",result.image.left).put("right",result.image.right);
        }
        return result;
    }
    JSONObject info(){return question;}
    boolean matches(Activity page) throws JSONException {
        NativeQuestion now=read(page);
        return now!=null && fields.equals(now.fields) && choices.equals(now.choices) &&
            question.getString("key").equals(now.question.getString("key"));
    }
    boolean write(JSONArray answers) throws JSONException {
        if(!fields.isEmpty()){
            if(answers.length()!=fields.size())return false;
            for(int i=0;i<fields.size();i++){
                TextView field=fields.get(i);
                if(!field.isShown() || !field.isEnabled())return false;
                field.setText(answers.getString(i));
                if(!answers.getString(i).contentEquals(field.getText()))return false;
            }
            return true;
        }
        for(int i=0;i<choices.size();i++){
            CompoundButton item=choices.get(i);
            boolean select=false;
            for(int j=0;j<answers.length();j++)select|=answers.getString(j).equals(String.valueOf((char)('A'+i)));
            if(item.isChecked()==select || (item instanceof RadioButton && !select))continue;
            if(!item.isShown() || !item.isEnabled())return false;
            item.performClick();
            if(item.isChecked()!=select)return false;
        }
        return true;
    }
}
