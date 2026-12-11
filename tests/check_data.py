"""Host-side data checks. No Android runtime required."""
import json, re, sqlite3, pathlib
root=pathlib.Path(__file__).resolve().parents[1]
s=(root/'app/src/main/java/rs/greencloud/teretana/WorkoutStore.java').read_text()
sqls=re.findall(r'db\.execSQL\((.*?)\);',s,re.S)
def sql(x):return ''.join(json.loads(y) for y in re.findall(r'"(?:[^"\\]|\\.)*"',x))
con=sqlite3.connect(':memory:')
for x in sqls[:2]: con.execute(sql(x))
con.execute("INSERT INTO entries VALUES(1,'2026-12-08','Sklekovi','stari zapis','[10,12]')")
for x in sqls[2:]:con.execute(sql(x))
assert con.execute('SELECT exercise,reps,weights,photo FROM entries').fetchone()==('Sklekovi','[10,12]','[]','')
con.execute("UPDATE entries SET weights='[0,12.5]' WHERE id=1")
assert json.loads(con.execute('SELECT weights FROM entries').fetchone()[0])==[0,12.5]
con.execute("INSERT INTO wellness VALUES('2026-12-10',7.5,86,2.3,4,'')")
con.execute("INSERT INTO meals VALUES(1,'2026-12-10','Pileća prsa',200,330,62,0,7.2,'Ručak')")
con.execute("INSERT INTO meals VALUES(2,'2026-12-10','Pirinač',150,195,4.05,42.3,.45,'Ručak')")
assert con.execute('SELECT SUM(kcal),SUM(protein) FROM meals').fetchone()==(525,66.05)
cat=root/'app/src/main/assets/guides'; guides=json.loads((cat/'catalog.json').read_text()); assert len(guides)==20 and all((cat/g['image']).exists() for g in guides)
main=(root/'app/src/main/java/rs/greencloud/teretana/MainActivity.java').read_text()
foods=re.search(r'String\[\] FOODS=\{(.*?)\};',main,re.S).group(1)
nutr=re.search(r'double\[\]\[\] NUTR=\{(.*?)\};',main,re.S).group(1)
assert len(re.findall(r'"[^"]+"',foods))==len(re.findall(r'\{[^}]+\}',nutr))==35
print('OK: migration preserves old workout; meal totals, wellness table, 20 guide assets, 35 food records.')
