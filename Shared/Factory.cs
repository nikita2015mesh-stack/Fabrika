using System;
using System.IO;

public class Factory
{
    public const int W=10,H=5,N=W*H,Capacity=N*3;
    public int Open=1,Surveyed=1,Alloy,Precision;
    public byte[] Deposit=new byte[Capacity],Material=new byte[Capacity],A=new byte[Capacity],B=new byte[Capacity];
    public Factory(){for(int i=0;i<N;i++)if(Ore(i))Deposit[i]=1;}
    public string LandPrice=>Surveyed==Open?"РАЗВЕДКА 8 СЛ.":Open==1?"КУПИТЬ 30 СЛ. 3 Ш.":"КУПИТЬ 5 СПЛ. 2 МОТ.";
    public bool Explore(){
        if(Open>=3)return false;
        if(Surveyed==Open){
            if(Plates+Kind.Sum(k=>Cost[k])<20){Error="СНАЧАЛА НАКОПИ ЗАПАС НА БУР И ПЕЧЬ";return false;}
            if(Plates<8){Error="ДЛЯ РАЗВЕДКИ НУЖНО 8 СЛИТКОВ";return false;}
            Plates-=8;
            var sites=Enumerable.Range(N*Open,N).Where(i=>i%10 is >=1 and <=8).ToArray();
            Random.Shared.Shuffle(sites);
            for(int j=0;j<8;j++)Deposit[sites[j]]=(byte)(j<3?1:j<6?Open+1:2);
            Surveyed++;
        }else{
            if(Open==1){
                if(Plates+Kind.Sum(k=>Cost[k])<42){Error="ОСТАВЬ 12 СЛ. НА БУР И ПЕЧЬ";return false;}
                if(Plates<30||Gears<3){Error="НУЖНО 30 СЛИТКОВ И 3 ШЕСТЕРНИ";return false;}
                Plates-=30;Gears-=3;
            }else{
                if(Alloy<5||Engines<2){Error="НУЖНО 5 СПЛАВОВ И 2 МОТОРА";return false;}
                Alloy-=5;Engines-=2;
            }
            Open++;
        }
        return true;
    }
    public record Recipe(string Name,int Price,int Motors,byte Left,byte Right,byte Output,int Icon);
    public static readonly string[] Goods={"","ЖЕЛЕЗО","НИКЕЛЬ","ТИТАН","СПЛАВ","ШЕСТ.+","ПРУТ","ЛИСТ","ПРОВОД","ЛЕНТА","СТАЛЬ","ВАЛ","ОБОД","КАТУШКА","ПАНЦИРЬ","РОТОР","ШЕСТ.","МОТОР","СЛИТОК","ВТУЛКА","ПРУЖИНА","МОДУЛЬ"};
    public static readonly Recipe[] Recipes={
        new("ПРОКАТ",8,0,1,0,6,5),
        new("ВАЛЬЦЫ",9,0,1,0,7,3),
        new("ВОЛОЧИЛЬНЯ",10,0,2,0,8,7),
        new("РЕЗАК",8,0,7,0,9,3),
        new("КОНВЕРТЕР",14,0,6,1,10,8),
        new("ТОКАРНЫЙ",12,0,6,0,11,6),
        new("ГИБОЧНЫЙ",12,0,9,0,12,5),
        new("НАМОТЧИК",14,0,8,6,13,7),
        new("БРОНЕЦЕХ",20,1,10,3,14,5),
        new("БАЛАНСИР",18,0,11,13,15,6),
        new("ФРЕЗЕР",12,0,12,6,16,3),
        new("МОТОРНЫЙ",22,0,15,10,17,6),
        new("ЛИТЕЙНАЯ",9,0,1,0,18,2),
        new("РАСТОЧКА",10,0,18,0,19,7),
        new("НАВИВКА",14,0,9,2,20,6),
        new("РЕДУКТОР",18,0,19,16,5,5),
        new("СВАРКА",18,0,10,2,4,8),
        new("АМОРТИЗАТОР",21,1,20,11,21,7),
        new("КОМПОЗИТ",24,1,21,14,5,8),
        new("ДИНАМО",20,1,13,21,17,6)
    };
    public static readonly Recipe[] Process=new Recipe[13].Concat(Recipes).ToArray();
    static Factory(){
        Process[10]=new("ТИГЕЛЬ",18,0,1,2,4,8);
        Process[11]=new("СТАНОК",24,1,4,3,5,5);
    }
    public static bool Stored(byte m)=>m is 4 or 5 or 16 or 17 or 18;
    public static readonly string[] Names=new string[]{"СНОС","БУР","ЛЕНТА","ПЕЧЬ","ДРОБИЛКА","ДЕЛИТЕЛЬ","ПРЕСС","СБОРЩИК","ТУРБОБУР","ИНДУКТОР","ТИГЕЛЬ","СТАНОК","СКЛАД"}.Concat(Recipes.Select(r=>r.Name)).ToArray();
    public static readonly int[] Cost=new int[]{0,6,1,6,10,4,12,16,15,20,18,24,5}.Concat(Recipes.Select(r=>r.Price)).ToArray();
    public static readonly int[] Motors=new int[]{0,0,0,0,0,0,0,0,1,2,0,1,0}.Concat(Recipes.Select(r=>r.Motors)).ToArray();
    public byte[] Kind=new byte[Capacity],Dir=new byte[Capacity],Cargo=new byte[Capacity],Branch=new byte[Capacity];
    public int Plates=18,Gears,Engines,Steps;
    public int Tanks; public Workshop Shop=new();
    public static readonly string[] Parts={
        "ЛЕВЫЕ КАТКИ","ПРАВЫЕ КАТКИ","ЛЕВАЯ ЗВЕЗДА","ПРАВАЯ ЗВЕЗДА",
        "ЛЕВАЯ ЛЕНТА","ПРАВАЯ ЛЕНТА","ЛЕВЫЙ КОЖУХ","ПРАВЫЙ КОЖУХ",
        "ОСНОВАНИЕ","ЛЕВЫЙ БОРТ","ПРАВЫЙ БОРТ","ЛОБОВАЯ ПЛИТА",
        "КОРМОВАЯ ПЛИТА","ПАЛУБА","ЛЮК ВОДИТЕЛЯ","ФАРЫ",
        "ЛЕВЫЙ МОТОР","ПРАВЫЙ МОТОР","РЕМЕНЬ","РАДИАТОР","КРЫШКА МОТОРА","ВЫХЛОП",
        "ПОГОН","ПРИВОД","ОСНОВА БАШНИ","МАСКА","СТВОЛ","КРЫША БАШНИ","ЛЮК КОМАНДИРА","ЭМБЛЕМА"};
    public static readonly int[] Milestones={0,8,16,22,30};
    public static int CostAt(int i,int resource)
    {
        if(i<0 || i>=Parts.Length)return 0;
        if(resource==2)return i is 16 or 17?1:0;
        if(resource==1)return i is 2 or 3 or 22 or 23 or 28?1:0;
        return i switch {<8=>1,<16=>2,<22=>0,24 or 27=>2,_=>1};
    }
    public string Error="";
    public static bool Ore(int i)=>i is 11 or 12 or 31 or 32 or 37 or 38;
    public static bool Rotary(int k)=>k is 1 or 2 or 4 or 5 or 8 or 10 or 11 or >=13;
    public int Next(int i,int turn=0)=>((Dir[i]+turn)%4) switch {
        0 when i%W<W-1=>i+1, 0 when i/N+1<Open=>i+N-W+1, 1 when i%N<N-W=>i+W,
        2 when i%W>0=>i-1, 2 when i>=N=>i-N+W-1, 3 when i%N>=W=>i-W, _=>-1 };
    // Relative to the exit facing right: +1 enters from below, -1 from above.
    public int BeltCurve(int i)
    {
        bool Feeds(int turn)
        {
            int j=Next(i,turn);
            return j>=0 && Rotary(Kind[j]) &&
                (Next(j)==i || (Kind[j]==5 && Next(j,1)==i));
        }
        if(Kind[i]!=2 || Feeds(2))return 0;
        return (Feeds(1)?1:0)-(Feeds(3)?1:0);
    }
    public bool Build(int i,int tool,int dir)
    {
        Error="";
        if(i<0||i>=Open*N)return false;
        int old=Kind[i];
        if(tool is 1 or 8 && Deposit[i]==0) Error="БУР СТАВЬ НА РУДУ";
        else if(tool!=0 && old!=0 && old!=tool) Error="СНАЧАЛА СНЕСИ";
        else if(old==tool)
        {
            if(tool is 6 or 7) Branch[i]^=1;
            if(Rotary(tool)) Dir[i]=(byte)((Dir[i]+1)%4);
            return true;
        }
        else if(Plates<Cost[tool]) Error="МАЛО СЛИТКОВ";
        else if(Engines<Motors[tool]) Error="МАЛО МОТОРОВ";
        if(Error!="") return false;
        Plates+=Cost[old]-Cost[tool];
        Engines+=Motors[old]-Motors[tool];
        Kind[i]=(byte)tool;
        Dir[i]=(byte)dir;
        A[i]=B[i]=Material[i]=Cargo[i]=Branch[i]=0;
        Waiting[i]=false;
        return true;
    }
    readonly byte[] incoming=new byte[Capacity];
    public readonly bool[] Waiting=new bool[Capacity];
    public void Tick()
    {
        Steps++;
        Array.Clear(incoming);
        for(int i=0;i<Open*N;i++)
        {
            switch(Kind[i])
            {
                case 1: case 8:
                    Material[i]=Deposit[i];Cargo[i]=(byte)(Kind[i]==1?1:2);break;
                case 10: case 11: case >=13:
                    var recipe=Process[Kind[i]];
                    if(Cargo[i]==0 && A[i]>0 && (recipe.Right==0||B[i]>0)){
                        A[i]--;
                        if(recipe.Right!=0)B[i]--;
                        Cargo[i]=1;Material[i]=recipe.Output;
                    }
                    break;
                case 12:
                    if(Material[i]==16)Gears+=Cargo[i];
                    if(Material[i]==17)Engines+=Cargo[i];
                    if(Material[i]==18)Plates+=Cargo[i];
                    if(Material[i]==4)Alloy+=Cargo[i];
                    if(Material[i]==5)Precision+=Cargo[i];
                    Cargo[i]=0;break;
                case 3: case 9:
                    Plates+=Cargo[i]*(Kind[i]==9?2:1);
                    Cargo[i]=0;
                    break;
                case 6 when Branch[i]==0 && Steps%4==0 && Plates>=4:
                    Plates-=2; Gears++; break;
                case 7 when Branch[i]==0 && Steps%6==0 && Precision>0:
                    Precision--; Engines+=2; break;
                case 7 when Branch[i]==0 && Steps%6==0 && Gears>=2 && Plates>=2:
                    Gears-=2; Plates-=2; Engines++; break;
            }
        }
        for(int i=0;i<Open*N;i++)
        {
            if(Cargo[i]==0) continue;
            int ways=Kind[i]==5?2:1;
            for(int n=0;n<ways;n++)
            {
                int turn=(Branch[i]+n)%ways;
                int j=Next(i,turn);
                if(j<0)continue;
                byte m=Material[i];
                if(Process[Kind[j]] is Recipe target){
                    bool first=m==target.Left;
                    if(!first && m!=target.Right)continue;
                    var bin=first?A:B;
                    if(bin[j]+Cargo[i]>8)continue;
                    bin[j]+=Cargo[i];Cargo[i]=0;
                    if(ways==2)Branch[i]=(byte)(1-turn);
                    break;
                }
                if(Cargo[j]!=0||incoming[j]!=0)continue;
                if(!(Kind[j] switch {
                    2 or 5=>true, 3 or 9=>m==1, 4=>m<=3, 12=>Stored(m), _=>false
                }))continue;
                Material[j]=m;
                incoming[j]=Kind[i]==4?(byte)Math.Min(4,Cargo[i]*2):Cargo[i];
                Cargo[i]=0;
                if(ways==2) Branch[i]=(byte)(1-turn);
                break;
            }
        }
        for(int i=0;i<Open*N;i++)
        {
            Waiting[i]=Kind[i]==2 && Cargo[i]>0;
            if(incoming[i]>0) Cargo[i]=incoming[i];
        }
    }
    static string PathName=>Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"fabrika-v2.bin");
    public bool Transient; public void Save(){if(!Transient)Save(PathName);}
    public void Save(string path)
    {
        using(var writer=new BinaryWriter(File.Create(path+".tmp")))
        {
            writer.Write(Plates);writer.Write(Gears);writer.Write(Engines);writer.Write(Steps);
            foreach(var a in new[]{Kind,Dir,Cargo,Branch})writer.Write(a,0,N);
            writer.Write(0);writer.Write(Tanks);writer.Write(6);
            writer.Write(System.Text.Json.JsonSerializer.Serialize(Shop,SaveJson.Default.Workshop));
            writer.Write(Open);writer.Write(Surveyed);writer.Write(Alloy);writer.Write(Precision);
            foreach(var a in new[]{Kind,Dir,Cargo,Branch})writer.Write(a,N,Capacity-N);
            writer.Write(Deposit);writer.Write(Material);writer.Write(A);writer.Write(B);
        }
        File.Move(path+".tmp",path,true);
    }
    public static Factory Load()=>Load(PathName);
    public static Factory Load(string path)
    {
        if(!File.Exists(path))return new();
        using var r=new BinaryReader(File.OpenRead(path));
        var f=new Factory{Plates=r.ReadInt32(),Gears=r.ReadInt32(),Engines=r.ReadInt32(),Steps=r.ReadInt32()};
        foreach(var a in new[]{f.Kind,f.Dir,f.Cargo,f.Branch})r.BaseStream.ReadExactly(a,0,N);
        Array.Fill(f.Material,(byte)1,0,N);
        if(r.BaseStream.Position==r.BaseStream.Length)return f;
        int stage=r.ReadInt32();f.Tanks=r.ReadInt32();
        int version=r.BaseStream.Position==r.BaseStream.Length?3:r.ReadInt32();
        if(version is 5 or 6){f.Shop=System.Text.Json.JsonSerializer.Deserialize(r.ReadString(),SaveJson.Default.Workshop);
            if(version==6){
                f.Open=r.ReadInt32();f.Surveyed=r.ReadInt32();f.Alloy=r.ReadInt32();f.Precision=r.ReadInt32();
                foreach(var a in new[]{f.Kind,f.Dir,f.Cargo,f.Branch})r.BaseStream.ReadExactly(a,N,Capacity-N);
                foreach(var a in new[]{f.Deposit,f.Material,f.A,f.B})r.BaseStream.ReadExactly(a);
            }
        }
        else if(version is 3 or 4){
            if(version==3)stage=Milestones[Math.Clamp(stage,0,4)];
            var d=Plan.Sample(0);
            if(stage<30)for(int i=0;i<stage;i++)d.Paid.Add(i+1,Price.Old(i));
            f.Shop.Add(d);
        }else throw new InvalidDataException("Версия сохранения "+version);
        return f;
    }
}
