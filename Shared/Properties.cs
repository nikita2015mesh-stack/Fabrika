using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    record Field(string Name,int Value,int Min,int Max,Action<Part,int> Set);
    List<Field> Fields(Part p){
        var a=new List<Field>();
        void F(string name,int value,int min,int max,Action<Part,int> set)=>a.Add(new(name,value,min,max,set));
        if(p.K==Kind.Мотор)F("ЦИЛИНДРЫ",p.Cylinders,2,4,(q,v)=>q.Cylinders=v);
        if(p.Gun)F("КАЛИБР ММ",p.Bore,20,200,(q,v)=>q.Bore=v);
        F("X",p.X,-300,300,(q,v)=>Move(q,v,q.Y,q.Z));
        F("Y",p.Y,-300,300,(q,v)=>Move(q,q.X,v,q.Z));
        F("ВЫСОТА ОСИ",p.Z,0,180,(q,v)=>Move(q,q.X,q.Y,v));
        F("ДЛИНА",p.L,1,240,(q,v)=>{
            q.Profile=q.Profile.Select(t=>new Vector2(t.X*v/q.L,t.Y)).ToList();
            q.Points=q.Points.Select(t=>new Vector2(t.X*v/q.L,t.Y)).ToList();q.L=v;
            if(q.Wheel)q.H=v;
        });
        F("ШИРИНА",p.W,1,150,(q,v)=>{
            q.Points=q.Points.Select(t=>new Vector2(t.X,t.Y*v/q.W)).ToList();q.W=v;
        });
        F("ВЫСОТА",p.H,1,100,(q,v)=>{q.Profile=q.Profile.Select(t=>new Vector2(t.X,t.Y*v/q.H)).ToList();q.H=v;});
        F("УГОЛ",p.Angle,-180,180,(q,v)=>q.Angle=v);
        F("СКОС",p.Slope,0,45,(q,v)=>q.Slope=v);
        F("БРОНЯ",p.Armor,1,12,(q,v)=>q.Armor=v);
        F("МАТЕРИАЛ",p.Material,0,2,(q,v)=>q.Material=v);
        F("СЛОЙ",p.Layer,0,100,(q,v)=>q.Layer=v);
        F("ОПОРА",p.Parent,0,Doc.Next-1,(q,v)=>q.Parent=v);
        F("ГРУППА",p.Group,0,999,(q,v)=>q.Group=v);
        if(p.K==Kind.Башня)F("СЕКТОР",p.Sector,0,360,(q,v)=>q.Sector=v);
        F("ПРОФИЛЬ",p.Style,0,4,(q,v)=>q.Style=v);
        F("ЦВЕТ",p.Paint.Color,0,colors.Length-1,(q,v)=>q.Paint=q.Paint with{Color=v});
        F("КАМУФЛЯЖ",p.Paint.Pattern,0,3,(q,v)=>q.Paint=q.Paint with{Pattern=v});
        F("МАСШТАБ",p.Paint.Scale,2,30,(q,v)=>q.Paint=q.Paint with{Scale=v});
        F("ПОВОРОТ УЗОРА",p.Paint.Angle,0,180,(q,v)=>q.Paint=q.Paint with{Angle=v});
        F("ИЗНОС",p.Paint.Wear,0,10,(q,v)=>q.Paint=q.Paint with{Wear=v});
        F("НОМЕР",p.Number,0,999,(q,v)=>q.Number=v);
        F("ШАГ РЯДА",spacing,1,80,(q,v)=>spacing=v);
        F("РЕБРО / ТОЧКА",vertex,0,Math.Max(0,Shape.Local(Doc.Find(p.Parent)??p).Length-1),(q,v)=>vertex=v);
        if(p.Points.Count>=3){
            int i=vertex%p.Points.Count;
            for(int j=0;j<2;j++){
                bool x=j==0;
                F(x?"ТОЧКА X":"ТОЧКА Y",(int)(x?p.Points[i].X:p.Points[i].Y),-150,150,(q,v)=>{
                    var t=q.Points[i];var delta=x?new Vector2(v-t.X,0):new Vector2(0,v-t.Y);
                    q.Points[i]+=delta;
                    if(edge)q.Points[(i+1)%q.Points.Count]+=delta;
                    if(symmetry)for(int k=0;k<q.Points.Count;k++)
                        if(q.Points[k]==new Vector2(t.X,-t.Y))q.Points[k]+=new Vector2(delta.X,-delta.Y);
                });
            }
        }
        return a;
    }
    void Properties(){
        var p=Pick;if(p==null)return;
        var fields=Fields(p);property=Math.Clamp(property,0,fields.Count-1);
        var f=fields[property];
        void Set(int n)=>Change((d,q)=>{
            n=Math.Clamp(n,f.Min,f.Max);
            f.Set(q,n);
            if(group&&q.Group!=0&&f.Name is "ДЛИНА" or "ЦВЕТ" or "ШИРИНА")
                foreach(var other in d.Parts.Where(o=>o!=q&&o.Group==q.Group))f.Set(other,n);
        });
        Btn(820,120,280,p.Name+" #"+p.Id,()=>ListScreen(7));
        Btn(820,178,55,"<",()=>property=(property+fields.Count-1)%fields.Count);
        Btn(876,178,168,f.Name,()=>ListScreen(10),true);
        Btn(1045,178,55,">",()=>property=(property+1)%fields.Count);
        Btn(820,236,64,"-",()=>Set(f.Value-1));
        Btn(886,236,148,$"{f.Value}",()=>Input(false,s=>{if(int.TryParse(s,out int v))Set(v);}));
        Btn(1036,236,64,"+",()=>Set(f.Value+1));
        Text($"{f.Min} ... {f.Max}",960,310,Mint,13);
        Box(824,334,272,18,Panel);Box(824,334,Math.Clamp(272*(f.Value-f.Min)/Math.Max(1,f.Max-f.Min),0,272),18,Gold);
        buttons.Add((new(820,324,280,42),()=>slider=Set));
        range=(f.Min,f.Max);
        Text($"{p.L} X {p.Width:F1} X {p.H}",960,390,Color.White,14);
        Text($"МАССА {Balance.Mass(p):F1}",960,425,Mint,14);
        Text(Balance.Cost(p).ToString(),960,460,Gold,15);
        Btn(820,484,280,"СРАВНИТЬ",()=>screen=11);
    }
    Action<int> slider;
    (int min,int max) range;
    void Slide(float x)=>slider?.Invoke(range.min+(int)Math.Round((range.max-range.min)*Math.Clamp((x-824)/272,0,1)));
    bool letters;
    void Input(bool name,Action<string> done){letters=name;input="";accept=done;}
    void KeyboardPanel(){
        Box(110,140,900,450,Ink);
        Text(input+"_",560,180,Gold);
        string chars=letters?"АБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ0123456789 ":"0123456789-";
        for(int i=0;i<chars.Length;i++){
            char c=chars[i];Btn(130+i%11*78,220+i/11*64,76,c.ToString(),()=>{if(input.Length<16)input+=c;});
        }
        Btn(130,500,280,"ОТМЕНА",()=>input=null);
        Btn(420,500,280,"СТЕРЕТЬ",()=>{if(input.Length>0)input=input[..^1];});
        Btn(710,500,270,"ВВОД",()=>{if(input.Trim().Length>0)accept(input.Trim());input=null;},true);
    }
}


