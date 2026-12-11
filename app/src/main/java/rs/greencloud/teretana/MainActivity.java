package rs.greencloud.teretana;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.provider.MediaStore;
import android.widget.ImageView;
import android.text.TextWatcher;
import android.text.Editable;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.UUID;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

public final class MainActivity extends Activity {
    private static final int BACKGROUND = 0xff101814;
    private static final int SURFACE = 0xff202d26;
    private static final int FIELD = 0xff2b3a31;
    private static final int TEXT = 0xfff3f8f4;
    private static final int MUTED = 0xffbccdc1;
    private static final int ACCENT = 0xffbaf58e;
    private static final Locale SERBIAN = Locale.forLanguageTag("sr-Latn-RS");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d. MMMM yyyy.", SERBIAN);
    private static final String[] EXERCISES = {
        "Sklekovi", "Zgibovi", "Čučanj", "Iskorak", "Bench press", "Kosi bench press",
        "Mrtvo dizanje", "Rumunsko mrtvo dizanje", "Veslanje", "Lat pulldown", "Potisak za ramena",
        "Lateralno podizanje", "Biceps pregib", "Triceps na sajli", "Propadanja",
        "Leg press", "Nožna ekstenzija", "Nožni pregib", "Podizanje na prste", "Trbušnjaci"
    };

    private final List<EditText> series = new ArrayList<>();
    private final List<EditText> weights = new ArrayList<>();
    private ArrayList<String> draftWeights = new ArrayList<>();
    private String draftPhoto = "";
    private int page = 0; // 0 editor, 1 history, 2 plan, 3 daily, 4 progress
    private LocalDate dailyDate = LocalDate.now();
    private JSONArray catalog = new JSONArray();
    private LinearLayout guidePanel, photoPanel;
    private static final int CAMERA = 301, GALLERY = 302;
    private long restEnds = 0;
    private final android.os.Handler timerHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private TextView timerLabel;
    private final Runnable ticker = new Runnable() { public void run() {
        long remaining = Math.max(0, (restEnds - android.os.SystemClock.elapsedRealtime()+999)/1000);
        if (timerLabel != null) timerLabel.setText(remaining>0 ? "Pauza: " + (remaining/60) + ":" + String.format(Locale.ROOT,"%02d",remaining%60) : "Pauza završena");
        if (remaining>0) timerHandler.postDelayed(this,500);
    }};
    private WorkoutStore store;
    private LinearLayout body;
    private LinearLayout setRows;
    private AutoCompleteTextView exercise;
    private EditText notes;
    private Button dateButton;
    private LocalDate date;
    private LocalDate historyDate;
    private long editingId;
    private boolean history;
    private String draftExercise = "";
    private String draftNotes = "";
    private ArrayList<String> draftReps = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        store = new WorkoutStore(this);
        date = LocalDate.now();
        try (InputStream in = getAssets().open("guides/catalog.json")) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(); byte[] bytes = new byte[4096]; int n;
            while ((n=in.read(bytes))!=-1) out.write(bytes,0,n);
            catalog = new JSONArray(out.toString("UTF-8"));
        } catch (Exception ignored) {}
        if (state != null) {
            date = readDate(state.getString("date"));
            historyDate = readDate(state.getString("historyDate"));
            history = state.getBoolean("history");
            page = state.getInt("page", history?1:0);
            dailyDate = LocalDate.parse(state.getString("dailyDate",LocalDate.now().toString()));
            draftPhoto = state.getString("photo", "");
            ArrayList<String> restoredWeights=state.getStringArrayList("weights"); if(restoredWeights!=null) draftWeights=restoredWeights;
            editingId = state.getLong("editingId");
            draftExercise = state.getString("exercise", "");
            draftNotes = state.getString("notes", "");
            ArrayList<String> restored=state.getStringArrayList("reps"); if(restored!=null) draftReps=restored;
        }
        render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        captureDraft();
        out.putString("date", date.toString());
        out.putString("historyDate", historyDate == null ? null : historyDate.toString());
        out.putBoolean("history", history);
        out.putInt("page",page); out.putString("dailyDate",dailyDate.toString());
        out.putStringArrayList("weights",draftWeights); out.putString("photo",draftPhoto);
        out.putLong("editingId", editingId);
        out.putString("exercise", draftExercise);
        out.putString("notes", draftNotes);
        out.putStringArrayList("reps", draftReps);
    }

    @Override protected void onDestroy() {
        timerHandler.removeCallbacks(ticker);
        store.close();
        super.onDestroy();
    }

    private static LocalDate readDate(String isoDate) {
        return isoDate == null ? null : LocalDate.parse(isoDate);
    }

    private void render() {
        LinearLayout root = column();
        root.setBackgroundColor(BACKGROUND);
        root.setFocusableInTouchMode(true);
        root.setPadding(dp(20), dp(14), dp(20), 0);

        TextView title = label("Teretana", 32, TEXT, true);
        add(root, title, 0);
        LinearLayout tabs = row();
        String[] nav={"Trening","Istorija","Plan","Dan","Napredak"};
        for(int i=0;i<nav.length;i++) { final int dest=i; Button tab=button(nav[i],page==i); tab.setTextSize(11); tab.setPadding(dp(3),0,dp(3),0); LinearLayout.LayoutParams lp=weighted(); lp.leftMargin=dp(i==0?0:4); tabs.addView(tab,lp); tab.setOnClickListener(v -> {captureDraft(); hideKeyboard(); page=dest; history=dest!=0; render();}); }
        add(root,tabs,12);
        timerLabel=null;

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, dp(16), 0, dp(22));
        body = column();
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        root.requestFocus();
        if(page==1) renderHistory(); else if(page==2) renderPlan(); else if(page==3) renderDaily(); else if(page==4) renderProgress(); else renderEditor();
    }

    private void renderEditor() {
        LinearLayout card = card();
        add(body, card, 0);
        add(card, label(editingId == 0 ? "Upiši vežbu" : "Izmeni unos", 23, TEXT, true), 0);
        add(card, label("Datum", 14, MUTED, true), 18);
        dateButton = button(dateText(date), false);
        dateButton.setOnClickListener(v -> pickDate(date, picked -> {
            date = picked;
            dateButton.setText(dateText(date));
        }));
        add(card, dateButton, 6);

        add(card, label("Vežba", 14, MUTED, true), 16);
        exercise = new AutoCompleteTextView(this);
        styleField(exercise, "Pretraži ili upiši naziv", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        exercise.setSingleLine(true);
        TreeSet<String> choices = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String name : EXERCISES) choices.add(name);
        choices.addAll(store.exercises());
        exercise.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line,
            new ArrayList<>(choices)));
        exercise.setThreshold(1);
        exercise.setText(draftExercise, false);
        add(card, exercise, 6);
        Button allExercises=button("Prikaži sve vežbe",false); allExercises.setOnClickListener(v -> exercise.showDropDown()); add(card,allExercises,6);
        guidePanel=column(); add(card,guidePanel,10); updateGuide();
        exercise.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence x,int st,int c,int a){} public void onTextChanged(CharSequence x,int st,int before,int c){updateGuide();} public void afterTextChanged(Editable e){}});
        photoPanel=column(); add(card,photoPanel,12); updatePhoto();
        LinearLayout photoActions=row(); Button camera=button("Slikaj spravu",false), gallery=button("Galerija",false);
        photoActions.addView(camera,weighted()); photoActions.addView(gallery,weighted());
        camera.setOnClickListener(v -> {captureDraft(); try{startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE),CAMERA);}catch(Exception e){toast("Kamera nije dostupna.");}});
        gallery.setOnClickListener(v -> {captureDraft(); Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE); try{startActivityForResult(i,GALLERY);}catch(Exception e){toast("Galerija nije dostupna.");}}); add(card,photoActions,6);

        add(card, label("Serije", 14, MUTED, true), 18);
        setRows = column();
        series.clear(); weights.clear();
        add(card, setRows, 4);
        if (draftReps.isEmpty()) addSeries("");
        else for (int i=0;i<draftReps.size();i++) addSeries(draftReps.get(i),i<draftWeights.size()?draftWeights.get(i):"");
        Button more = button("+ Dodaj seriju", false);
        more.setOnClickListener(v -> {
            addSeries("");
            series.get(series.size() - 1).requestFocus();
        });
        add(card, more, 8);
        timerLabel=label("Tajmer odmora",14,MUTED,true); add(card,timerLabel,14);
        LinearLayout timers=row(); for(int sec:new int[]{60,90,120}) {Button b=button(sec+" s",false); timers.addView(b,weighted()); b.setOnClickListener(v->{restEnds=android.os.SystemClock.elapsedRealtime()+sec*1000L; timerHandler.removeCallbacks(ticker); ticker.run();});} add(card,timers,6);
        if(restEnds>android.os.SystemClock.elapsedRealtime()){timerHandler.removeCallbacks(ticker);ticker.run();}

        add(card, label("Beleška · opciono", 14, MUTED, true), 18);
        notes = new EditText(this);
        styleField(notes, "Npr. druga serija sporijim tempom",
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        notes.setGravity(Gravity.TOP | Gravity.START);
        notes.setMinLines(2);
        notes.setText(draftNotes);
        add(card, notes, 6);
        Button save = button("Sačuvaj unos", true);
        save.setOnClickListener(v -> save());
        add(card, save, 18);
        if (editingId != 0) {
            Button cancel = button("Otkaži izmene", false);
            cancel.setOnClickListener(v -> {
                clearDraft();
                history = true; page=1;
                hideKeyboard();
                render();
            });
            add(card, cancel, 8);
        }
    }

    private void addSeries(String value) { addSeries(value,""); }
    private void addSeries(String value,String weight) {
        LinearLayout line = row();
        TextView number = label("Serija " + (series.size() + 1), 15, TEXT, true);
        line.addView(number, new LinearLayout.LayoutParams(dp(62), -2));
        EditText reps = new EditText(this);
        styleField(reps, "Pon.", InputType.TYPE_CLASS_NUMBER);
        reps.setSingleLine(true);
        reps.setText(value);
        line.addView(reps, weighted());
        series.add(reps);
        EditText kg=new EditText(this); styleField(kg,"kg",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL); kg.setSingleLine(true); kg.setText(weight); line.addView(kg,weighted()); weights.add(kg);

        Button remove = button("×", false);
        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        removeParams.leftMargin = dp(8);
        line.addView(remove, removeParams);
        remove.setContentDescription("Ukloni seriju " + series.size());
        remove.setOnClickListener(v -> {
            if (series.size() == 1) {
                reps.setText(""); kg.setText("");
                reps.requestFocus();
                return;
            }
            series.remove(reps); weights.remove(kg);
            setRows.removeView(line);
            for (int i = 0; i < setRows.getChildCount(); i++) {
                LinearLayout remaining = (LinearLayout) setRows.getChildAt(i);
                ((TextView) remaining.getChildAt(0)).setText("Serija " + (i + 1));
                remaining.getChildAt(3).setContentDescription("Ukloni seriju " + (i + 1));
            }
        });
        add(setRows, line, 6);
    }

    private void captureDraft() {
        if (page!=0 || exercise == null || notes==null) return;
        draftExercise = exercise.getText().toString();
        draftNotes = notes.getText().toString();
        draftReps.clear();
        for (EditText reps : series) draftReps.add(reps.getText().toString());
        draftWeights.clear(); for(EditText kg:weights) draftWeights.add(kg.getText().toString());
    }

    private void clearDraft() {
        editingId = 0;
        date = LocalDate.now();
        draftExercise = "";
        draftNotes = "";
        draftReps.clear(); draftWeights.clear(); draftPhoto="";
    }

    private void save() {
        String name = exercise.getText().toString().trim();
        if (name.isEmpty()) {
            exercise.setError("Izaberi ili upiši vežbu.");
            exercise.requestFocus();
            return;
        }
        List<Integer> values = new ArrayList<>();
        for (EditText reps : series) {
            try {
                int count = Integer.parseInt(reps.getText().toString().trim());
                if (count < 1) throw new NumberFormatException();
                values.add(count);
            } catch (NumberFormatException error) {
                reps.setError("Unesi pozitivan broj ponavljanja.");
                reps.requestFocus();
                return;
            }
        }
        List<Double> kgValues=new ArrayList<>();
        for(EditText kg:weights){String raw=kg.getText().toString().trim().replace(',','.'); try{Double val=raw.isEmpty()?null:Double.parseDouble(raw); if(val!=null && (!Double.isFinite(val)||val<0))throw new NumberFormatException(); kgValues.add(val);}catch(NumberFormatException e){kg.setError("Neispravna težina");return;}}
        try {
            store.save(new WorkoutStore.Entry(editingId, date, name, notes.getText().toString().trim(), values,kgValues,draftPhoto));
        } catch (RuntimeException error) {
            Toast.makeText(this, "Čuvanje nije uspelo. Pokušaj ponovo.", Toast.LENGTH_LONG).show();
            return;
        }
        historyDate = date;
        clearDraft();
        history = true; page=1;
        hideKeyboard();
        render();
        Toast.makeText(this, "Trening je sačuvan.", Toast.LENGTH_SHORT).show();
    }

    private void renderHistory() {
        LinearLayout filters = row();
        Button filter = button(historyDate == null ? "Izaberi datum" : dateText(historyDate), false);
        filter.setOnClickListener(v -> pickDate(historyDate == null ? LocalDate.now() : historyDate, day -> {
            historyDate = day;
            render();
        }));
        filters.addView(filter, weighted());
        if (historyDate != null) {
            Button all = button("Svi datumi", true);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.leftMargin = dp(8);
            filters.addView(all, params);
            all.setOnClickListener(v -> {
                historyDate = null;
                render();
            });
        }
        add(body, filters, 0);
        List<WorkoutStore.Entry> entries = store.entries(historyDate);
        if (entries.isEmpty()) {
            LinearLayout empty = card();
            add(empty, label(historyDate == null ? "Još nema treninga." : "Nema treninga za ovaj datum.",
                17, TEXT, true), 0);
            add(body, empty, 14);
        }

        LocalDate previousDate = null;
        for (WorkoutStore.Entry entry : entries) {
            if (!entry.date.equals(previousDate)) {
                add(body, label(dateText(entry.date), 15, ACCENT, true), 18);
                previousDate = entry.date;
            }
            LinearLayout item = card();
            add(item, label(entry.exercise, 21, TEXT, true), 0);
            List<String> details = new ArrayList<>();
            for (int i = 0; i < entry.reps.size(); i++) {
                details.add("Serija " + (i + 1) + " · " + entry.reps.get(i) + " pon." + (entry.weights.get(i)==null?"":" · "+fmt(entry.weights.get(i))+" kg"));
            }
            add(item, label(String.join("\n", details), 15, MUTED, false), 8);
            if (!entry.notes.isEmpty()) add(item, label(entry.notes, 16, TEXT, false), 10);
            if(!entry.photo.isEmpty()) showPhoto(item,entry.photo);

            LinearLayout actions = row();
            Button edit = button("Izmeni", false);
            edit.setOnClickListener(v -> edit(entry));
            actions.addView(edit, weighted());
            Button delete = button("Obriši", false);
            delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Obriši unos?")
                .setMessage(entry.exercise + " · " + dateText(entry.date))
                .setNegativeButton("Otkaži", null)
                .setPositiveButton("Obriši", (dialog, which) -> {
                    try {
                        store.delete(entry.id);
                        if (editingId == entry.id) clearDraft();
                        render();
                    } catch (RuntimeException error) {
                        Toast.makeText(this, "Brisanje nije uspelo.", Toast.LENGTH_LONG).show();
                    }
                }).show());
            LinearLayout.LayoutParams params = weighted();
            params.leftMargin = dp(8);
            actions.addView(delete, params);
            add(item, actions, 12);
            add(body, item, 8);
        }
    }

    private void edit(WorkoutStore.Entry entry) {
        if (editingId == entry.id) {
            history = false; page=0;
            render();
            return;
        }
        boolean hasDraft = editingId != 0 || !draftExercise.trim().isEmpty() || !draftNotes.trim().isEmpty()
            || !draftPhoto.isEmpty() || draftWeights.stream().anyMatch(value -> !value.trim().isEmpty())
            || draftReps.stream().anyMatch(value -> !value.trim().isEmpty());
        if (hasDraft) {
            new AlertDialog.Builder(this).setTitle("Odbaci trenutni unos?")
                .setMessage("Nesačuvani unos će biti zamenjen izabranim treningom.")
                .setNegativeButton("Otkaži", null)
                .setPositiveButton("Nastavi", (dialog, which) -> openEntry(entry)).show();
        } else {
            openEntry(entry);
        }
    }

    private void openEntry(WorkoutStore.Entry entry) {
        editingId = entry.id;
        date = entry.date;
        draftExercise = entry.exercise;
        draftNotes = entry.notes;
        draftReps.clear();
        for (int reps : entry.reps) draftReps.add(Integer.toString(reps));
        draftWeights.clear(); for(Double kg:entry.weights) draftWeights.add(kg==null?"":kg.toString()); draftPhoto=entry.photo;
        history = false; page=0;
        render();
    }

    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    private static String fmt(double x){return String.format(Locale.forLanguageTag("sr-Latn-RS"),"%.1f",x).replaceAll(",0$","");}
    private void updateGuide(){
        if(guidePanel==null||exercise==null)return; guidePanel.removeAllViews(); String name=exercise.getText().toString().trim();
        for(int i=0;i<catalog.length();i++){JSONObject g=catalog.optJSONObject(i); if(g==null||!g.optString("name").equalsIgnoreCase(name))continue;
            add(guidePanel,label(g.optString("group"),14,ACCENT,true),0);
            try(InputStream in=getAssets().open("guides/"+g.optString("image"))){ImageView im=new ImageView(this); im.setImageBitmap(BitmapFactory.decodeStream(in));im.setAdjustViewBounds(true); im.setContentDescription("Šematski prikaz početka i završetka pokreta: "+name);add(guidePanel,im,6);}catch(Exception ignored){}
            add(guidePanel,label(g.optString("steps"),15,TEXT,false),8);add(guidePanel,label(g.optString("caution"),14,0xfff2cb94,false),7);
            List<WorkoutStore.Entry> previous=store.entries(null); for(WorkoutStore.Entry e:previous) if(e.exercise.equalsIgnoreCase(name)&&e.id!=editingId){StringBuilder last=new StringBuilder("Prethodni unos · "+DATE.format(e.date)+"\n");for(int k=0;k<e.reps.size();k++){if(k>0)last.append(" · ");last.append(e.reps.get(k)).append(" pon.");if(e.weights.get(k)!=null)last.append(" × ").append(fmt(e.weights.get(k))).append(" kg");} add(guidePanel,label(last.toString(),13,MUTED,false),9);break;}
            return;
        }
        if(!name.isEmpty())add(guidePanel,label("Za ovu vežbu još nema ugrađenog vodiča. Možeš da uneseš sopstvenu belešku i fotografiju sprave.",13,MUTED,false),0);
    }
    private void showPhoto(LinearLayout parent,String name){
        if(name.isEmpty()||!name.matches("[a-f0-9-]+\\.jpg"))return;
        File file=new File(getFilesDir(),name); Bitmap b=BitmapFactory.decodeFile(file.getAbsolutePath()); if(b==null)return;
        ImageView image=new ImageView(this);image.setImageBitmap(b);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setContentDescription("Fotografija sprave");LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(180));p.topMargin=dp(8);parent.addView(image,p);
        image.setOnClickListener(v->{ImageView full=new ImageView(this);full.setImageBitmap(b);full.setAdjustViewBounds(true);new AlertDialog.Builder(this).setView(full).setPositiveButton("Zatvori",null).show();});
    }
    private void updatePhoto(){if(photoPanel==null)return;photoPanel.removeAllViews();add(photoPanel,label("Fotografija sprave · opciono",14,MUTED,true),0);if(!draftPhoto.isEmpty()){showPhoto(photoPanel,draftPhoto);Button remove=button("Ukloni fotografiju iz unosa",false);remove.setOnClickListener(v->{draftPhoto="";updatePhoto();});add(photoPanel,remove,5);}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||(request!=CAMERA&&request!=GALLERY))return;
        try{Bitmap b=null;if(request==CAMERA&&data.getExtras()!=null)b=(Bitmap)data.getExtras().get("data");
            if(request==GALLERY&&data.getData()!=null){BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(data.getData())){BitmapFactory.decodeStream(in,null,options);}int sample=1;while(Math.max(options.outWidth,options.outHeight)/sample>1200)sample*=2;options.inJustDecodeBounds=false;options.inSampleSize=sample;try(InputStream in=getContentResolver().openInputStream(data.getData())){b=BitmapFactory.decodeStream(in,null,options);}}
            if(b==null){toast("Fotografija nije učitana.");return;}String name=UUID.randomUUID()+".jpg";try(FileOutputStream out=openFileOutput(name,MODE_PRIVATE)){if(!b.compress(Bitmap.CompressFormat.JPEG,86,out))throw new java.io.IOException("jpeg");}draftPhoto=name;updatePhoto();toast("Fotografija je dodata. Sačuvaj unos.");
        }catch(Exception e){toast("Fotografija nije sačuvana.");}}
    private void renderPlan(){
        add(body,label("Predlog nedeljnog plana",23,TEXT,true),0);add(body,label("3–4 treninga nedeljno · menjaj Push i Pull · 1–2 dana odmora po potrebi. Počni lagano, ostavi 2–3 ponavljanja u rezervi. Plan nije rehabilitacioni program.",15,MUTED,false),8);
        add(body,label("Primer: ponedeljak Push, sreda Pull, petak noge + trup; sledeće nedelje rotiraj. Četvrti trening je opciono lagani Push ili Pull.",14,MUTED,false),8);
        planCard("PUSH", "Grudi · triceps · ramena (samo bez bola)",new String[]{"Sklekovi","Kosi bench press","Triceps na sajli","Lateralno podizanje"},new String[]{"2 × 8–12 (viši oslonac po potrebi)","2 × 8–12 (blag nagib, lagano)","3 × 10–15","2 × 12–15 (lagano)"});
        planCard("PULL", "Leđa · biceps",new String[]{"Veslanje","Lat pulldown","Biceps pregib"},new String[]{"3 × 10–12 (neutralni hvat)","2 × 10–12 (ispred glave)","3 × 10–12"});
        planCard("NOGE + TRUP", "Kvadriceps · zadnja loža · trup",new String[]{"Leg press","Nožni pregib","Podizanje na prste","Trbušnjaci"},new String[]{"3 × 10–12","3 × 10–15","3 × 12–15","2 × 10–15"});
        add(body,label("Ako se javi bol ili pulsiranje u ramenu, prekini vežbu; izbegavaj povlačenje iza vrata, duboka propadanja i trening do otkaza dok ne dobiješ savet fizioterapeuta.",14,0xfff2cb94,false),14);
    }
    private void planCard(String title,String subtitle,String[] exercises,String[] sets){LinearLayout c=card();add(c,label(title,21,ACCENT,true),0);add(c,label(subtitle,14,MUTED,false),4);for(int i=0;i<exercises.length;i++){final String name=exercises[i];Button b=button(name+"\n"+sets[i]+"   ›",false);b.setOnClickListener(v->{Runnable open=()->{clearDraft();draftExercise=name;page=0;history=false;render();};if(editingId!=0||!draftExercise.trim().isEmpty()||!draftNotes.trim().isEmpty()||!draftPhoto.isEmpty()||draftReps.stream().anyMatch(x->!x.isEmpty())||draftWeights.stream().anyMatch(x->!x.isEmpty()))new AlertDialog.Builder(this).setTitle("Zameni trenutni unos?").setNegativeButton("Otkaži",null).setPositiveButton("Nastavi",(d,w)->open.run()).show();else open.run();});add(c,b,8);}add(body,c,12);}
    private EditText numberField(LinearLayout parent,String title,Double value){add(parent,label(title,14,MUTED,true),12);EditText e=new EditText(this);styleField(e,"Opciono",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);e.setSingleLine(true);if(value!=null)e.setText(Double.toString(value));add(parent,e,5);return e;}
    private Double number(EditText e,double max){String raw=e.getText().toString().trim().replace(',','.');if(raw.isEmpty())return null;try{double x=Double.parseDouble(raw);if(!Double.isFinite(x)||x<0||x>max)throw new NumberFormatException();return x;}catch(NumberFormatException ex){e.setError("Proveri vrednost (0–"+max+")");throw ex;}}
    private static void put(ContentValues v,String key,Double x){if(x==null)v.putNull(key);else v.put(key,x);}
    private void renderDaily(){
        add(body,label("Dnevni pregled",23,TEXT,true),0);Button day=button(dateText(dailyDate),false);day.setOnClickListener(v->pickDate(dailyDate,d->{dailyDate=d;render();}));add(body,day,8);
        List<ContentValues> meals=store.meals(dailyDate);double kcal=0,protein=0,carbs=0,fat=0;for(ContentValues m:meals){kcal+=m.getAsDouble("kcal");protein+=m.getAsDouble("protein");carbs+=m.getAsDouble("carbs");fat+=m.getAsDouble("fat");}
        LinearLayout summary=card();add(summary,label(fmt(kcal)+" kcal",30,ACCENT,true),0);add(summary,label("Proteini  "+fmt(protein)+" g   ·   UH  "+fmt(carbs)+" g\nMasti  "+fmt(fat)+" g",16,TEXT,false),8);add(summary,label("Ukupno iz evidentiranih obroka; nutritivne vrednosti su procene. Proveri deklaraciju proizvoda.",13,MUTED,false),8);List<WorkoutStore.Entry> workouts=store.entries(dailyDate);int sets=0,reps=0;for(WorkoutStore.Entry e:workouts){sets+=e.reps.size();for(int n:e.reps)reps+=n;}add(summary,label(workouts.size()+" vežbi · "+sets+" serija · "+reps+" ponavljanja",14,ACCENT,true),10);add(body,summary,10);
        ContentValues saved=store.wellness(dailyDate);LinearLayout c=card();add(c,label("Oporavak",20,TEXT,true),0);
        EditText sleep=numberField(c,"San (sati, npr. 7.5)",saved.getAsDouble("sleep")),weight=numberField(c,"Telesna težina (kg)",saved.getAsDouble("weight")),water=numberField(c,"Popijena voda (litri)",saved.getAsDouble("water")),energy=numberField(c,"Energija (0–5)",saved.getAsDouble("energy"));
        add(c,label("Beleška o oporavku / ramenu",14,MUTED,true),12);EditText n=new EditText(this);styleField(n,"Kako se osećaš?",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);n.setMinLines(2);n.setText(saved.getAsString("notes"));add(c,n,5);
        Button save=button("Sačuvaj oporavak",true);save.setOnClickListener(v->{try{ContentValues values=new ContentValues();put(values,"sleep",number(sleep,24));put(values,"weight",number(weight,500));put(values,"water",number(water,20));put(values,"energy",number(energy,5));values.put("notes",n.getText().toString());store.saveWellness(dailyDate,values);hideKeyboard();toast("Dnevni podaci sačuvani.");}catch(NumberFormatException ignored){}catch(Exception e){toast("Čuvanje nije uspelo.");}});add(c,save,12);add(body,c,12);
        Button meal=button("+ Dodaj namirnicu / obrok",true);meal.setOnClickListener(v->mealDialog(null));add(body,meal,16); add(body,label("Sačuvaj podatke o oporavku pre promene datuma ili dodavanja obroka.",12,MUTED,false),5);
        for(ContentValues m:meals){LinearLayout item=card();add(item,label(m.getAsString("name")+" · "+fmt(m.getAsDouble("grams"))+" g",17,TEXT,true),0);add(item,label(m.getAsString("meal")+" · "+fmt(m.getAsDouble("kcal"))+" kcal · P "+fmt(m.getAsDouble("protein"))+" g · UH "+fmt(m.getAsDouble("carbs"))+" g · M "+fmt(m.getAsDouble("fat"))+" g",14,MUTED,false),5);LinearLayout actions=row();Button edit=button("Izmeni",false),del=button("Obriši",false);actions.addView(edit,weighted());actions.addView(del,weighted());edit.setOnClickListener(v->mealDialog(m));del.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Obriši namirnicu?").setNegativeButton("Otkaži",null).setPositiveButton("Obriši",(d,w)->{store.deleteMeal(m.getAsLong("id"));render();}).show());add(item,actions,6);add(body,item,8);}
    }
    // kcal, protein, carbohydrates, fat per 100 g. Generic approximate values, not brand-specific.
    private static final String[] FOODS={"Pileća prsa, pečena","Ćuretina, pečena","Jaje, celo","Pirinač, kuvan","Ovsene pahuljice, suve","Krompir, kuvan","Banana","Jabuka","Grčki jogurt 2%","Mleko 2.8%","Whey izolat, prah","Tuna u vodi, oceđena","Losos, pečen","Govedina, pečena","Integralni hleb","Testenina, kuvana","Brokoli, kuvan","Pasulj, kuvan","Bademi","Maslinovo ulje","Mladi sir, nemasni","Paradajz","Krastavac","Kikiriki puter","Pomorandža","Skyr, običan","Sočivo, kuvano","Kukuruz, kuvan","Puter","Med","Svinjski file, pečen","Čokolada, crna","Avokado","Kefir","Posni sir"};
    private static final double[][] NUTR={{165,31,0,3.6},{135,29,0,1.8},{143,12.6,0.7,9.5},{130,2.7,28.2,0.3},{389,16.9,66.3,6.9},{87,1.9,20.1,0.1},{89,1.1,22.8,0.3},{52,0.3,13.8,0.2},{73,9.9,3.9,2},{56,3.3,4.7,2.8},{370,85,4,2},{116,25.5,0,0.8},{206,22,0,12},{217,26,0,12},{247,13,41,4.2},{158,5.8,30.9,0.9},{35,2.4,7.2,0.4},{127,8.7,22.8,0.5},{579,21.2,21.6,49.9},{884,0,0,100},{80,12,3,2},{18,0.9,3.9,0.2},{15,0.7,3.6,0.1},{588,25,20,50},{47,0.9,11.8,0.1},{63,11,4,0.2},{116,9,20,0.4},{96,3.4,21,1.5},{717,0.9,0.1,81},{304,0.3,82.4,0},{143,26,0,3.5},{598,7.8,45.9,42.6},{160,2,8.5,14.7},{52,3.5,4.8,2},{85,13,3,2}};
    private void mealDialog(ContentValues existing){
        LinearLayout form=column();form.setPadding(dp(18),dp(6),dp(18),dp(16));ScrollView scroll=new ScrollView(this);scroll.addView(form);
        add(form,label("Pretraži namirnicu ili upiši svoju",14,TEXT,true),0);AutoCompleteTextView name=new AutoCompleteTextView(this);styleField(name,"Npr. pileća prsa",InputType.TYPE_CLASS_TEXT);name.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_dropdown_item_1line,FOODS));name.setThreshold(1);add(form,name,5);Button catalogButton=button("Prikaži bazu namirnica",false);catalogButton.setOnClickListener(v->name.showDropDown());add(form,catalogButton,5);
        double g=existing==null?100:existing.getAsDouble("grams");EditText grams=numberField(form,"Količina (g)",g);
        EditText k=numberField(form,"Kalorije na 100 g (kcal)",existing==null?null:existing.getAsDouble("kcal")*100/g),p=numberField(form,"Proteini na 100 g",existing==null?null:existing.getAsDouble("protein")*100/g),ch=numberField(form,"Ugljeni hidrati na 100 g",existing==null?null:existing.getAsDouble("carbs")*100/g),f=numberField(form,"Masti na 100 g",existing==null?null:existing.getAsDouble("fat")*100/g);
        String[] types={"Doručak","Ručak","Večera","Užina"}; android.widget.Spinner meal=new android.widget.Spinner(this);meal.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,types));add(form,meal,9);
        TextView calc=label("",15,ACCENT,true);add(form,calc,12);Runnable recalc=()->{try{double amount=Double.parseDouble(grams.getText().toString().replace(',','.'));double kk=Double.parseDouble(k.getText().toString().replace(',','.'));double pp=Double.parseDouble(p.getText().toString().replace(',','.'));double cc=Double.parseDouble(ch.getText().toString().replace(',','.'));double ff=Double.parseDouble(f.getText().toString().replace(',','.'));calc.setText("Ukupno: "+fmt(amount*kk/100)+" kcal · P "+fmt(amount*pp/100)+" g · UH "+fmt(amount*cc/100)+" g · M "+fmt(amount*ff/100)+" g");}catch(Exception ex){calc.setText("Unesi količinu i nutritivne vrednosti.");}};
        for(EditText e:new EditText[]{grams,k,p,ch,f})e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence x,int st,int c,int a){}public void onTextChanged(CharSequence x,int st,int before,int c){recalc.run();}public void afterTextChanged(Editable x){}});
        name.setOnItemClickListener((a,v,position,id)->{String selected=(String)a.getItemAtPosition(position);for(int i=0;i<FOODS.length;i++)if(FOODS[i].equals(selected)){k.setText(""+NUTR[i][0]);p.setText(""+NUTR[i][1]);ch.setText(""+NUTR[i][2]);f.setText(""+NUTR[i][3]);break;}});
        if(existing!=null){name.setText(existing.getAsString("name"));for(int i=0;i<types.length;i++)if(types[i].equals(existing.getAsString("meal")))meal.setSelection(i);}
        recalc.run();AlertDialog dialog=new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert).setTitle(existing==null?"Dodaj namirnicu":"Izmeni namirnicu").setView(scroll).setNegativeButton("Otkaži",null).setPositiveButton("Sačuvaj",null).create();dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{String nm=name.getText().toString().trim();if(nm.isEmpty()){name.setError("Upiši naziv");return;}Double amount=number(grams,10000),kk=number(k,1000),pp=number(p,100),cc=number(ch,100),ff=number(f,100);if(amount==null||amount<=0||kk==null||pp==null||cc==null||ff==null){toast("Popuni količinu i sve nutritivne vrednosti.");return;}ContentValues cv=new ContentValues();if(existing!=null)cv.put("id",existing.getAsLong("id"));cv.put("name",nm);cv.put("grams",amount);cv.put("kcal",amount*kk/100);cv.put("protein",amount*pp/100);cv.put("carbs",amount*cc/100);cv.put("fat",amount*ff/100);cv.put("meal",meal.getSelectedItem().toString());store.saveMeal(dailyDate,cv);dialog.dismiss();render();}catch(NumberFormatException ignored){}catch(Exception e){toast("Čuvanje nije uspelo.");}});
    }
    private void renderProgress(){
        add(body,label("Napredak",24,TEXT,true),0);List<WorkoutStore.Entry> entries=store.entries(null);LocalDate since=LocalDate.now().minusDays(6);java.util.Set<LocalDate> days=new java.util.HashSet<>();int sets=0,reps=0;double volume=0;java.util.Map<String,Double> maxes=new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for(WorkoutStore.Entry e:entries){boolean week=!e.date.isBefore(since)&&!e.date.isAfter(LocalDate.now());if(week){days.add(e.date);sets+=e.reps.size();}for(int i=0;i<e.reps.size();i++){Double kg=e.weights.get(i);if(week){reps+=e.reps.get(i);if(kg!=null)volume+=kg*e.reps.get(i);}if(kg!=null)maxes.merge(e.exercise,kg,Math::max);}}
        LinearLayout c=card();add(c,label("Poslednjih 7 dana",16,MUTED,true),0);add(c,label(days.size()+" dana treninga",28,ACCENT,true),8);add(c,label(sets+" serija · "+reps+" ponavljanja\n"+fmt(volume)+" kg ukupnog volumena (unete težine × ponavljanja)",15,TEXT,false),8);add(body,c,12);
        LinearLayout best=card();add(best,label("Najveća evidentirana težina",20,TEXT,true),0);if(maxes.isEmpty())add(best,label("Dodaj težinu uz serije da bi video napredak.",14,MUTED,false),8);else for(java.util.Map.Entry<String,Double> e:maxes.entrySet())add(best,label(e.getKey()+" · "+fmt(e.getValue())+" kg",16,ACCENT,false),7);add(body,best,10);
        LinearLayout recovery=card();add(recovery,label("Istorija oporavka",20,TEXT,true),0);List<ContentValues> wellness=store.wellnessHistory();if(wellness.isEmpty())add(recovery,label("Još nema dnevnih podataka.",14,MUTED,false),8);for(ContentValues w:wellness){StringBuilder line=new StringBuilder(DATE.format(LocalDate.parse(w.getAsString("day"))));if(w.getAsDouble("sleep")!=null)line.append(" · San ").append(fmt(w.getAsDouble("sleep"))).append(" h");if(w.getAsDouble("weight")!=null)line.append(" · ").append(fmt(w.getAsDouble("weight"))).append(" kg");if(w.getAsDouble("water")!=null)line.append(" · Voda ").append(fmt(w.getAsDouble("water"))).append(" l");if(w.getAsDouble("energy")!=null)line.append(" · Energija ").append(fmt(w.getAsDouble("energy"))).append("/5");add(recovery,label(line.toString(),15,TEXT,false),8);}add(body,recovery,10);
    }

    private interface DateSelection {
        void accept(LocalDate day);
    }

    private void pickDate(LocalDate initial, DateSelection selection) {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, day) ->
            selection.accept(LocalDate.of(year, month + 1, day)),
            initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dialog.setButton(DatePickerDialog.BUTTON_POSITIVE, "Izaberi", dialog);
        dialog.setButton(DatePickerDialog.BUTTON_NEGATIVE, "Otkaži", dialog);
        dialog.show();
    }

    private String dateText(LocalDate day) {
        return day.equals(LocalDate.now()) ? "Danas · " + DATE.format(day) : DATE.format(day);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private LinearLayout card() {
        LinearLayout layout = column();
        layout.setBackground(shape(SURFACE, 20));
        layout.setPadding(dp(16), dp(16), dp(16), dp(16));
        return layout;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(String value, boolean primary) {
        Button view = new Button(this);
        view.setText(value);
        view.setTextSize(14);
        view.setAllCaps(false);
        view.setTextColor(primary ? BACKGROUND : TEXT);
        view.setMinHeight(dp(48));
        view.setMinimumHeight(dp(48));
        view.setMinWidth(0);
        view.setMinimumWidth(0);
        view.setPadding(dp(10), dp(6), dp(10), dp(6));
        view.setStateListAnimator(null);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x336ea981),
            shape(primary ? ACCENT : FIELD, 12), shape(Color.WHITE, 12)));
        return view;
    }

    private void styleField(EditText field, String hint, int inputType) {
        field.setInputType(inputType);
        field.setTextSize(16);
        field.setTextColor(TEXT);
        field.setHintTextColor(MUTED);
        field.setHint(hint);
        field.setMinHeight(dp(48));
        field.setPadding(dp(12), dp(10), dp(12), dp(10));
        field.setBackground(shape(FIELD, 12));
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private void add(LinearLayout parent, View view, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        parent.addView(view, params);
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, -2, 1);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) getSystemService(InputMethodManager.class)
            .hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }
}
