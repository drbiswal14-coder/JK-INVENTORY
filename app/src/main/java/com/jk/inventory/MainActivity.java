package com.jk.inventory;

import android.app.*;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class MainActivity extends Activity {
    private final String PREF="jk_inventory", KEY="items", TX="transactions";
    private JSONArray items=new JSONArray();
    private LinearLayout root, listBox;
    private EditText search;
    private TextView summary;

    public void onCreate(Bundle b){ super.onCreate(b); load(); build(); }
    private int dp(int n){ return (int)(n*getResources().getDisplayMetrics().density); }
    private TextView text(String s,int size,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); if(bold)t.setTypeface(null,Typeface.BOLD); t.setPadding(dp(8),dp(7),dp(8),dp(7)); return t; }
    private EditText field(String hint){ EditText e=new EditText(this); e.setSingleLine(true); e.setHint(hint); e.setTextSize(15); return e; }
    private Button button(String s,Runnable r){ Button b=new Button(this); b.setText(s); b.setOnClickListener(v->r.run()); return b; }
    private void build(){
        ScrollView sc=new ScrollView(this); root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(14),dp(12),dp(14),dp(20)); sc.addView(root); setContentView(sc);
        TextView title=text("JK INVENTORY",23,true); title.setTextColor(0xff0d47a1); root.addView(title);
        root.addView(text("General + Industrial Spare Parts | Offline",13,false));
        summary=text("",14,true); root.addView(summary);
        root.addView(button("+ ADD NEW ITEM",()->addItem()));
        search=field("Search item / SAP code / equipment / rack"); root.addView(search); search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){render();} public void afterTextChanged(android.text.Editable e){}});
        root.addView(text("INVENTORY ITEMS",17,true)); listBox=new LinearLayout(this); listBox.setOrientation(1); root.addView(listBox); render();
        root.addView(button("TRANSACTION HISTORY",()->history()));
        root.addView(button("EXPORT CSV",()->exportCsv()));
    }
    private void load(){ try{String s=getSharedPreferences(PREF,0).getString(KEY,"[]"); items=new JSONArray(s);}catch(Exception e){items=new JSONArray();} }
    private void save(){getSharedPreferences(PREF,0).edit().putString(KEY,items.toString()).apply();}
    private void addItem(){
        LinearLayout box=new LinearLayout(this); box.setOrientation(1); String[] hints={"Item name (required)","SAP / UMC material code","Equipment number","Make / Manufacturer","Specification","Category","Rack / Location / Shelf","Unit (Nos, Set, Kg...)"}; EditText[] f=new EditText[hints.length];
        for(int i=0;i<hints.length;i++){f[i]=field(hints[i]);box.addView(f[i]);}
        f[0].setHint("Item name (required)"); f[7].setText("Nos");
        new AlertDialog.Builder(this).setTitle("Add Inventory Item").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            if(f[0].getText().toString().trim().isEmpty()){toast("Item name required");return;}
            try{JSONObject o=new JSONObject();String[] keys={"name","sap","equipment","make","spec","category","location","unit"};for(int i=0;i<keys.length;i++)o.put(keys[i],f[i].getText().toString().trim());o.put("qty",0);o.put("min",0);items.put(o);save();render();}catch(Exception e){toast("Could not save item");}
        }).show();
    }
    private void render(){ if(listBox==null)return; listBox.removeAllViews(); int total=items.length(), low=0; for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);if(o!=null&&o.optDouble("qty")<=o.optDouble("min"))low++;} summary.setText("Items: "+total+"     Low stock: "+low);
        String q=search==null?"":search.getText().toString().toLowerCase(Locale.ROOT); boolean any=false;
        for(int i=0;i<items.length();i++){ final int idx=i; JSONObject o=items.optJSONObject(i);if(o==null)continue;String hay=o.optString("name")+" "+o.optString("sap")+" "+o.optString("equipment")+" "+o.optString("location");if(!hay.toLowerCase(Locale.ROOT).contains(q))continue;any=true;
            LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(8),dp(8),dp(8),dp(8));card.setBackgroundColor(0xfff1f5f9);
            TextView name=text(o.optString("name"),17,true);card.addView(name);card.addView(text("SAP/UMC: "+o.optString("sap")+" | Equipment: "+o.optString("equipment"),12,false));card.addView(text("Make: "+o.optString("make")+" | Rack: "+o.optString("location"),12,false));card.addView(text("Stock: "+o.optDouble("qty")+" "+o.optString("unit")+" | Min: "+o.optDouble("min"),14,true));
            LinearLayout actions=new LinearLayout(this);actions.setOrientation(0);actions.addView(button("IN",()->changeStock(idx,1)));actions.addView(button("OUT",()->changeStock(idx,-1)));actions.addView(button("EDIT",()->editItem(idx)));actions.addView(button("DELETE",()->new AlertDialog.Builder(this).setMessage("Delete this item?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{items.remove(idx);save();render();}).show()));card.addView(actions);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(9);listBox.addView(card,lp);
        } if(!any)listBox.addView(text("No matching items. Tap ADD NEW ITEM to begin.",14,false));
    }
    private void changeStock(int idx,int sign){JSONObject o=items.optJSONObject(idx);if(o==null)return;EditText amount=field("Quantity");new AlertDialog.Builder(this).setTitle(sign>0?"Stock IN":"Stock OUT").setView(amount).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{try{double n=Double.parseDouble(amount.getText().toString());if(n<=0)throw new Exception();double old=o.optDouble("qty");if(sign<0&&n>old){toast("Insufficient stock");return;}o.put("qty",old+sign*n);log(o.optString("name"),sign>0?"IN":"OUT",n);save();render();}catch(Exception e){toast("Enter a valid quantity");}}).show();}
    private void editItem(int idx){JSONObject o=items.optJSONObject(idx);if(o==null)return;LinearLayout box=new LinearLayout(this);box.setOrientation(1);EditText min=field("Minimum stock level");min.setText(String.valueOf(o.optDouble("min")));EditText qty=field("Current stock");qty.setText(String.valueOf(o.optDouble("qty")));box.addView(min);box.addView(qty);new AlertDialog.Builder(this).setTitle("Update stock details").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{try{o.put("min",Double.parseDouble(min.getText().toString()));o.put("qty",Double.parseDouble(qty.getText().toString()));save();render();}catch(Exception e){toast("Enter valid numbers");}}).show();}
    private void log(String name,String type,double qty){try{JSONArray a=new JSONArray(getSharedPreferences(PREF,0).getString(TX,"[]"));JSONObject x=new JSONObject();x.put("item",name);x.put("type",type);x.put("qty",qty);x.put("date",new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.getDefault()).format(new Date()));a.put(x);getSharedPreferences(PREF,0).edit().putString(TX,a.toString()).apply();}catch(Exception ignored){}}
    private void history(){try{JSONArray a=new JSONArray(getSharedPreferences(PREF,0).getString(TX,"[]"));StringBuilder s=new StringBuilder();for(int i=a.length()-1;i>=0;i--){JSONObject x=a.getJSONObject(i);s.append(x.optString("date")).append(" | ").append(x.optString("type")).append(" ").append(x.optDouble("qty")).append(" | ").append(x.optString("item")).append("\n");}new AlertDialog.Builder(this).setTitle("Transaction History").setMessage(s.length()==0?"No transactions yet":s.toString()).setPositiveButton("Close",null).show();}catch(Exception e){toast("History unavailable");}}
    private void exportCsv(){try{StringBuilder s=new StringBuilder("Name,SAP-UMC,Equipment,Make,Specification,Category,Location,Unit,Quantity,Minimum\n");for(int i=0;i<items.length();i++){JSONObject o=items.getJSONObject(i);String[] k={"name","sap","equipment","make","spec","category","location","unit"};for(String x:k)s.append('"').append(o.optString(x).replace("\"","\"\"")).append("\",");s.append(o.optDouble("qty")).append(',').append(o.optDouble("min")).append('\n');}android.content.Intent in=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);in.addCategory(android.content.Intent.CATEGORY_OPENABLE);in.setType("text/csv");in.putExtra(android.content.Intent.EXTRA_TITLE,"JK-Inventory.csv");startActivityForResult(in,42);csv=s.toString();}catch(Exception e){toast("Export failed");}}
    private String csv=""; protected void onActivityResult(int r,int c,android.content.Intent data){super.onActivityResult(r,c,data);if(r==42&&c==RESULT_OK&&data!=null)try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){out.write(csv.getBytes("UTF-8"));toast("CSV exported");}catch(Exception e){toast("Could not write CSV");}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
