using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    void Btn(int x,int y,int width,string label,Action click,bool active=false,int h=54){
        Box(x,y,width-3,h,active?Gold:Panel);
        Text(label,x+width/2,y+h/2,active?Ink:Color.White,Math.Clamp((width-10)/Math.Max(1,label.Length),7,16));
        buttons.Add((new(x,y,width-3,h),click));
    }
    void ListScreen(int n){returnScreen=screen;page=0;screen=n;}
    void ListItems(List<(string title,Action click)> items,int top=175){
        const int size=12;
        page=Math.Clamp(page,0,Math.Max(0,(items.Count-1)/size));
        for(int i=0;i<size&&i+page*size<items.Count;i++){
            var item=items[i+page*size];
            Btn(30+i%2*532,top+i/2*69,528,item.title,item.click,false,64);
        }
        if(items.Count==0)Text("СПИСОК ПУСТ",560,350,Mint);
        Btn(30,650,330,"НАЗАД",()=>screen=returnScreen);
        if(page>0)Btn(380,650,150,"<",()=>page--);
        Text((page+1).ToString(),570,678,Mint);
        if((page+1)*size<items.Count)Btn(620,650,150,">",()=>page++);
    }
    void Garage(){
        buttons.Clear();
        if(screen==15){DrawCity();return;}
        if(screen==16){Lobby();return;}
        if(screen==17){Sketch();return;}
        if(screen==14){Bench();return;}
        if(screen is 12 or 13){Arena();return;}
        if(screen==0){
            Text("ТАНКОВЫЙ ЦЕХ  /  ВЫПУЩЕНО "+world.Tanks,560,125,Gold,23);
            model.Show(this,samples[0],new(280,128,560,300),yaw,elevation,1.48f);
            Btn(40,545,1040,"АРЕНА / БОТ ИЛИ ДВА ИГРОКА",()=>screen=12);
            Btn(40,430,330,"С НУЛЯ",()=>{Shop.Add(new(){Name="ПРОЕКТ "+(Shop.Plans.Count+1)});OpenPlan(Shop.Index);},true,95);
            Btn(390,430,330,"ПО ОБРАЗЦУ",()=>ListScreen(2),false,95);
            Btn(740,430,340,"МОИ ЧЕРТЕЖИ",()=>ListScreen(1),false,95);
            Btn(40,620,330,"< ФАБРИКА",()=>garage=false);
            if(Doc!=null)Btn(390,620,690,"ПРОДОЛЖИТЬ / "+Doc.Name,()=>OpenPlan(Shop.Index));
        }else if(screen is 1 or 2){
            var plans=screen==1?Shop.Plans:samples;
            Text(screen==1?"МОИ ЧЕРТЕЖИ":"ВЫБЕРИ ОБРАЗЕЦ",560,92,Mint);
            for(int j=0;j<6&&page*6+j<plans.Count;j++){
                int i=page*6+j,x=30+j%3*356,y=146+j/3*232;
                var d=plans[i];
                Btn(x,y,348,"",()=>{if(screen==2){Shop.Add(d.Copy());OpenPlan(Shop.Index);}else OpenPlan(i);},false,220);
                Text(d.Name,x+174,y+26,Gold,15);
                Preview(d,x+172,y+108);
                Text($"{d.Paid.Count}/{d.Parts.Count}  "+Balance.Total(d.Parts),x+174,y+193,Color.White,12);
            }
            Btn(30,650,330,"НАЗАД",()=>screen=0);
            if(page>0)Btn(400,650,160,"<",()=>page--);
            if((page+1)*6<plans.Count)Btn(600,650,160,">",()=>page++);
            if(plans.Count==0)Text("ПОКА НЕТ ЧЕРТЕЖЕЙ",560,340,Gold);
        }else if(screen is 7 or 8 or 9 or 10){
            var list=new List<(string,Action)>();
            if(screen==9){
                for(int j=0;j<6;j++){int k=j;Btn(25+k*180,85,180,families[k],()=>{category=k;page=0;},category==k);}
                if(category==0){
                    foreach(int s in new[]{-1,1})list.Add(((s<0?"ЛЕВЫЙ":"ПРАВЫЙ")+" РЯД / "+count,()=>{
                        BeginSketch(Kind.Лента,false,s);
                    }));
                    list.Add(("КОЛЕС В РЯДУ "+count,()=>Input(false,t=>{if(int.TryParse(t,out int v))count=Math.Clamp(v,2,8);})));
                }
                foreach(var k in Enum.GetValues<Kind>().Where(k=>Family(k)==category))list.Add((k.ToString().ToUpperInvariant(),()=>AddPart(k)));
            }else if(screen==7){
                Text("УЗЛЫ / НОМЕР ОПОРЫ > ДЕТАЛЬ",560,105,Gold);
                foreach(var p in Doc.Parts)list.Add(($"{p.Parent} > {p.Id} {p.Name} "+(Shop.Current.Paid.ContainsKey(p.Id)?"OK":Shop.Ready(p)?"+":""),()=>{SelectPart(p.Id);screen=returnScreen;pan=-p.Pos*zoom;}));
            }else if(screen==8){
                Text("ПРОВЕРКА ЧЕРТЕЖА",560,105,Gold);
                foreach(var i in Balance.Check(Doc))list.Add(((i.Critical?"! ":"? ")+i.Id+" "+i.Text,()=>{SelectPart(i.Id);screen=3;view=0;}));
            }else{
                Text("СВОЙСТВА / "+Pick.Name,560,105,Gold);
                int i=0;foreach(var field in Fields(Pick)){int j=i++;list.Add((field.Name+" "+field.Value,()=>{property=j;screen=3;}));}
            }
            ListItems(list);
        }else if(screen==11){
            Text("ДО                      ПОСЛЕ",560,110,Gold);
            var a=Balance.Stats(Shop.Current);var b=Balance.Stats(Doc);
            for(int i=0;i<a.Length;i++){Text(a[i],285,180+i*60,Color.White,15);Text(b[i],835,180+i*60,a[i]==b[i]?Color.White:Mint,15);}
            Btn(360,650,400,"НАЗАД",()=>screen=3);
        }else{
            if(solid)Studio();else DrawPlan();
            if(screen==3)Design();
            if(screen==4)Production();
            if(screen is 5 or 6){
                Text((screen==5?"ВЫПУЩЕН / ":"ИСПЫТАНИЯ / ")+Doc.Name,560,78,Gold);
                int y=150;foreach(var s in Balance.Stats(Doc)){Text(s,960,y,Mint,Math.Min(14,274/s.Length));y+=52;}
                Btn(30,630,340,"В ЦЕХ",()=>screen=0);
                Btn(390,560,340,"АРЕНА",()=>screen=12);
                Btn(390,630,340,"ИСПЫТАТЬ",()=>{screen=6;run=0;});
                Btn(750,630,340,"ПОВТОРИТЬ",()=>{screen=4;NextPart();},true);
            }
        }
        if(confirm){
            buttons.Clear();Box(15,60,1090,672,Ink);
            var ids=Shop.RemoveSet(Draft,remove).ToArray();
            Text("СНЯТЬ И ВЕРНУТЬ РЕСУРСЫ?",560,112,Gold);
            int i=0;foreach(int id in ids.Skip(page*10).Take(10))Text(id+" "+Shop.Current.Find(id).Name,560,175+i++*40,Color.White,16);
            if(page>0)Btn(340,580,180,"<",()=>page--);
            if(ids.Length>(page+1)*10)Btn(600,580,180,">",()=>page++);
            Btn(40,655,500,"ОТМЕНА",Cancel);Btn(570,655,500,"СНЯТЬ "+ids.Length,Apply,true);
        }
        if(input!=null){buttons.Clear();KeyboardPanel();}
    }
    readonly List<Plan> samples=Enumerable.Range(0,5).Select(Plan.Sample).ToList();
    int toolsPage;
    Plan checkedPlan;
    Issue[] cachedIssues;
    void Design(){
        if(checkedPlan!=Doc){checkedPlan=Doc;cachedIssues=Balance.Check(Doc).ToArray();}
        var issue=cachedIssues.FirstOrDefault(i=>i.Id==selected)??cachedIssues.FirstOrDefault();
        Btn(20,54,252,Doc.Name,()=>Input(true,t=>Change((d,p)=>d.Name=t)));
        Btn(278,54,185,new[]{"СНАРУЖИ","РАЗРЕЗ","УЗЕЛ","РАЗНЕСТИ"}[view],()=>view=(view+1)%4);
        Btn(468,54,340,note!=""?note:issue?.Text??"ПРОВЕРКА OK",()=>ListScreen(8),issue?.Critical==true);
        Btn(820,54,280,panel?"СКРЫТЬ СВОЙСТВА":"СВОЙСТВА",()=>panel=!panel);
        if(panel)Properties();
        if(solid&&Pick!=null)Handles();
        void B(int i,string s,Action a,bool active=false)=>Btn(20+i*135,560,135,s,a,active);
        B(0,"ЕЩЕ "+(toolsPage+1)+"/3",()=>toolsPage=(toolsPage+1)%3);
        if(toolsPage==0){
            B(1,"УЗЛЫ",()=>ListScreen(7));B(2,solid?"ЧЕРТЕЖ":"В 3D",()=>{solid=!solid;points=false;},solid);
            B(3,"СИММЕТРИЯ",()=>symmetry=!symmetry,symmetry);
            B(4,"ГРУППА",()=>group=!group,group);
            if(Pick!=null){
                if(Pick.K is Kind.Днище or Kind.Башня or Kind.Рубка){
                    B(5,"КОНТУР",()=>BeginSketch(Pick.K,true));
                }else{
                B(5,"КОПИЯ",()=>Change((d,p)=>SelectPart(d.Duplicate(p,false).Id)));
                B(6,"ЗЕРКАЛО",()=>Change((d,p)=>SelectPart(d.Duplicate(p,true).Id)));
                }
                B(7,"УДАЛИТЬ",DeletePart);
            }
        }else if(toolsPage==1&&Pick!=null){
            B(1,"КОНТУР",()=>BeginSketch(Pick.K,true));
            if(Pick.K!=Kind.Лента)B(2,"ВЕРШИНЫ",()=>{points=false;Change((d,p)=>p.Points=Shape.Local(p).ToList());panel=true;property=Fields(Pick).Count-2;});
            B(3,"ТОЧКА "+vertex,()=>vertex=(vertex+1)%Shape.Local(Pick).Length);
            B(4,"РЕБРО",()=>edge=!edge,edge);
            if(Pick.K is not (Kind.Днище or Kind.Башня or Kind.Рубка))B(5,"ВДОЛЬ",Repeat);
            B(6,"СХЕМА +",()=>{Shop.Scheme=Pick.Paint;world.Save();note="СХЕМА СОХРАНЕНА";});
            B(7,"ОКРАСИТЬ",()=>Change((d,p)=>p.Paint=Shop.Scheme));
        }else if(toolsPage==2){
            B(1,"ЦЕНТР",()=>{pan=Vector2.Zero;zoom=3.1f;});
            B(2,"ОТМЕНА",()=>Undo(-1));B(3,"ПОВТОР",()=>Undo(1));
            if(Draft==null)B(4,"ДУБЛЬ",()=>{var d=Doc.Copy();d.Name=d.Name[..Math.Min(13,d.Name.Length)]+" II";Shop.Add(d);OpenPlan(Shop.Index);});
            B(5,"СМЕТА",()=>screen=11);B(6,"СЕТКА",()=>snap=!snap,snap);
        }
        for(int j=0;j<6;j++){int i=j;Btn(20+i*180,621,180,families[i],()=>{category=i;ListScreen(9);});}
        if(Draft==null){
            Btn(20,681,260,"< ЦЕХ",()=>screen=0);
            Btn(285,681,285,"СМЕТА "+Balance.Total(Doc.Parts),()=>screen=11);
            Btn(575,681,245,"ПРОВЕРИТЬ",()=>ListScreen(8));
            Btn(825,681,275,"СБОРКА",()=>{solid=true;screen=4;view=0;NextPart();},true);
        }else{
            Btn(20,681,365,"СБРОСИТЬ",Cancel);
            Text(Balance.Total(Doc.Parts).ToString(),555,708,Mint,15);
            Btn(725,681,375,"ПРИМЕНИТЬ",()=>{if(points&&Pick?.Points.Count<3)note="НУЖНЫ ТРИ ТОЧКИ";else{points=false;Apply();}},true);
        }
    }
    void NextPart(){SelectPart((Doc.Parts.FirstOrDefault(p=>Shop.Ready(p)&&Doc.Work.GetValueOrDefault(p.Id)>0)??Doc.Parts.FirstOrDefault(Shop.Ready)??Doc.Parts.LastOrDefault())?.Id??0);}
    int fitted;
    void Production(){
        Text($"{Doc.Name}   /   {Doc.Paid.Count} ИЗ {Doc.Parts.Count}",560,80,Gold);
        Btn(820,125,280,"ОПЕРАЦИИ",()=>ListScreen(7));
        var p=Pick;
        if(p!=null){
            Text(p.Name,960,214,Mint,14);Text(Balance.Cost(p).ToString(),960,257,Gold,16);
            bool paid=Doc.Paid.ContainsKey(p.Id);
            if(paid)Btn(820,305,280,"СНЯТЬ",()=>{Draft=Doc.Copy();remove=p.Id;Apply();});
            else if(Shop.Ready(p)){
                Btn(820,305,280,"ВЕРСТАК",OpenBench,true);
                Text($"ДЕТАЛИ {Done}/{Kit.For(p).Length}",960,403,Mint,15);
            }else Text("СНАЧАЛА #"+p.Dependencies().FirstOrDefault(i=>!Doc.Paid.ContainsKey(i)),960,335,Color.Salmon,14);
            Text(note,960,463,Color.Salmon,14);
            Btn(820,495,280,"ДОСТУПНАЯ",NextPart);
        }
        Btn(20,640,260,"ЧЕРТЕЖ",()=>{screen=3;note="";});
        Btn(20,565,260,solid?"ЧЕРТЕЖ 2D":"В 3D",()=>solid=!solid);
        Btn(290,640,260,"ПРОВЕРКА",()=>ListScreen(8));
        Btn(560,640,200,"ЦЕНТР",()=>{pan=Vector2.Zero;zoom=3.1f;});
        Btn(770,640,330,"ВЫПУСТИТЬ",()=>{
            if(Shop.Release(world)){world.Save();screen=5;pan=Vector2.Zero;zoom=3.1f;}
            else if(Balance.Check(Doc).Any(i=>i.Critical))ListScreen(8);
            else note="СБОРКА НЕ ЗАВЕРШЕНА";
        },Doc.Paid.Count==Doc.Parts.Count);
    }
}







