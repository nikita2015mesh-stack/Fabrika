using Microsoft.Xna.Framework;

// Coordinates are on the pixel workbench, independent of blueprint dimensions.
public record Piece(string Name,int X,int Y,string Art,string Description);
public static class Kit
{
    public static Piece[] For(Part p){
        var items=new List<Piece>();
        void Add(string name,int x,int y,string art)=>items.Add(new(name,x,y,art,PieceLore.Describe(p,name)));
        void Pair(string name,int x,int y,string art){
            Add(name+" Л",x,y,art);Add(name+" П",48-x,y,art);
        }
        switch(p.K){
            case Kind.Пулемет:case Kind.Ракетница:case Kind.Модуль:
                Add("ОПОРА",24,21,"rail");Add("ПРИВОД",24,16,"wheel");
                Add(p.K.ToString().ToUpperInvariant(),24,11,"box");
                Pair("КРЕПЕЖ",20,11,"pin");break;
            case Kind.Мотор:
                Add("БЛОК ЦИЛИНДРОВ",24,15,"block");
                Add("КОЛЕНВАЛ",24,22,"shaft");
                for(int i=0;i<p.Cylinders;i++){
                    int x=24-4*(p.Cylinders-1)+8*i,y=i==0||i==p.Cylinders-1?10:13;
                    Add("ШАТУН "+(i+1),x,y+5,"rod");
                    Add("ПОРШЕНЬ "+(i+1),x,y,"piston");
                }
                Add("МАХОВИК",42,22,"wheel");
                Add("ГОЛОВКА БЛОКА",24,5,"rail");
                Add("ФИЛЬТР",12,3,"box");break;
            case Kind.Лента:
                for(int i=0;i<7;i++)Add("ТРАК "+(i+1),6+i*6,7,"link");
                Add("ПЕРЕХОД",44,11,"joint");Add("ПЕРЕХОД",44,17,"joint");
                for(int i=0;i<7;i++)Add("ТРАК "+(8+i),42-i*6,21,"link");
                Add("ПЕРЕХОД",4,17,"joint");Add("ЗАМОК",4,11,"joint");break;
            case Kind.Подвеска:
                Add("БАЛКА",24,10,"rail");
                Pair("КРОНШТЕЙН",10,14,"rod");Pair("ПРУЖИНА",17,15,"spring");
                Add("ОСЬ",24,20,"shaft");Pair("ВТУЛКА",10,20,"hub");
                if(p.Classic>=0)for(int i=0;i<5;i++)Add("КАТОК "+(i+1),8+i*8,20,"roller");
                break;
            case Kind.Каток:case Kind.Звезда:case Kind.Направляющее:
                Add(p.K==Kind.Звезда?"ВЕНЕЦ":"ОБОД",24,14,"rim");
                Add("ДИСК",24,14,"wheel");Add("СТУПИЦА",24,14,"hub");
                Pair("БОЛТ",19,14,"pin");break;
            case Kind.Экипаж:
                Add("ПЛАТФОРМА",24,23,"rail");Pair("СИДЕНЬЕ",15,19,"box");
                Pair("СПИНКА",15,13,"piston");Pair("ЧЛЕН ЭКИПАЖА",15,9,"crew");
                Add("ПРИБОРЫ",24,14,"box");break;
            case Kind.Башня:case Kind.Рубка:case Kind.Надстройка:
                Add("ОСНОВАНИЕ",24,22,"rail");Pair("СТЕНКА",9,15,"wall");
                Add("ПАНЕЛЬ",24,15,"panel");Add("КРЫША",24,8,"rail");
                Add("ЛЮК",19,5,"box");Add("ПРИБОР",33,6,"hub");break;
            case Kind.Погон:case Kind.Привод:case Kind.Трансмиссия:
                Add("КАРТЕР",24,14,"block");Add("ВАЛ",24,14,"shaft");
                Pair("ШЕСТЕРНЯ",16,14,"wheel");Pair("ПОДШИПНИК",16,14,"hub");break;
            case Kind.Ствол:case Kind.Спарка:case Kind.Кожух:case Kind.Насадка:case Kind.Маска:
                Add("ЗАГОТОВКА",24,14,"rail");Pair("КОЖУХ",13,14,"box");
                Pair("МЕТКА",13,14,"pin");break;
            case Kind.Выхлоп:case Kind.Трос:case Kind.Поручень:case Kind.Антенна:
                Add("ОПОРА",24,20,"rail");Pair("СТОЙКА",12,14,"rod");
                Add(p.K==Kind.Выхлоп?"ТРУБА":"ПЕРЕМЫЧКА",24,9,"shaft");break;
            case Kind.Решетка:case Kind.Бак:case Kind.Радиатор:case Kind.Аккумулятор:case Kind.Укладка:
                Add("КОРПУС",24,14,"panel");
                for(int i=0;i<4;i++)Add((p.K switch{Kind.Радиатор=>"ТРУБКА ",Kind.Укладка=>"ЯЧЕЙКА ",Kind.Бак=>"ПЕРЕГОРОДКА ",Kind.Решетка=>"РЕЙКА ",_=>"СЕКЦИЯ "})+(i+1),15+i*6,14,"rod");
                Pair("РАЗЪЕМ",15,7,"hub");break;
            case Kind.Фара:case Kind.Прибор:case Kind.Люк:case Kind.Башенка:
                Add("РАМКА",24,14,"rim");Add(p.K==Kind.Люк?"КРЫШКА":"ЛИНЗА",24,14,"wheel");
                Add("ФИКСАТОР",24,22,"box");break;
            default:
                if(p.K>=Kind.Фара){
                    Add(p.K.ToString().ToUpperInvariant(),24,14,"box");Pair("КРЕПЕЖ",20,14,"pin");
                }else{
                    Add("ЛИСТ",24,14,"panel");Pair("РЕБРО",12,14,"wall");
                    Add("ВЕРХНЯЯ ПЛАНКА",24,7,"rail");Add("НИЖНЯЯ ПЛАНКА",24,21,"rail");
                    Pair("КРЕПЕЖ",12,7,"pin");Pair("КРЕПЕЖ",12,21,"pin");
                }
                break;
        }
        return items.ToArray();
    }
}
public partial class FactoryGame
{
    Piece[] kit;
    int held=-1;
    Vector2 hand;
    bool carrying;
    int Done=>Doc.Work.GetValueOrDefault(selected);
    static Vector2 Socket(Piece piece)=>new(40+piece.X*15,133+piece.Y*15);
    void OpenBench(){
        kit=Kit.For(Pick);screen=14;held=-1;carrying=false;note="";
    }
    void BenchPress(Vector2 pos){
        if(Done>=kit.Length)return;
        if(pos.X>=790&&pos.X<1100&&pos.Y>=142&&pos.Y<562){
            int index=Tray((int)(pos.Y-142)/140);
            if(index>=kit.Length)return;
            held=index;carrying=true;hand=pos;note="";return;
        }
        if(pos.X<780&&held>=0)Place(pos);
    }
    int Tray(int slot)=>Done+(slot+2*Done+selected)%Math.Min(3,kit.Length-Done);
    void Place(Vector2 pos){
        carrying=false;
        if(held<0||Done>=kit.Length)return;
        if(kit[held].Art!=kit[Done].Art||kit[held].Name!=kit[Done].Name){note="ВЫБЕРИ ДРУГУЮ ДЕТАЛЬ";held=-1;return;}
        if(Vector2.Distance(pos,Socket(kit[Done]))>48){note="СОВМЕСТИ ЦЕНТР С КРЕСТОМ";return;}
        Doc.Work[selected]=Done+1;held=-1;note="";world.Save();
    }
    void PieceArt(Piece part,Vector2 center,int s,bool ghost=false){
        void Rect(int x,int y,int w,int h,Color c){
            Box((int)center.X+x*s,(int)center.Y+y*s,w*s,h*s,ghost?Color.Lerp(c,Gold,.64f):c);
        }
        Color steel=new(101,140,159),light=new(192,225,222),dark=new(45,69,87),rust=new(217,117,57);
        void Plate(int w,int h,Color color){
            Rect(-w,-h,2*w,2*h,Ink);Rect(-w+1,-h+1,2*w-2,2*h-2,color);
            Rect(-w+1,-h+1,2*w-2,1,light);Rect(-w+1,h-2,2*w-2,1,dark);
        }
        void Disc(int r,Color color){
            for(int y=-r;y<=r;y++){
                int x=(int)Math.Sqrt(r*r-y*y);Rect(-x,y,2*x+1,1,color);
            }
        }
        switch(part.Art){
            case "roller":Disc(4,Ink);Disc(3,steel);Disc(2,dark);Disc(1,light);break;
            case "rim":Disc(10,Ink);Disc(9,steel);Disc(8,dark);Disc(7,Ink);break;
            case "wheel":Disc(6,Ink);Disc(5,steel);Disc(4,dark);Disc(3,light);Disc(2,steel);break;
            case "hub":Disc(3,Ink);Disc(2,rust);Disc(1,Gold);break;
            case "pin":Disc(1,Gold);Rect(0,0,1,1,Ink);break;
            case "rail":Plate(18,2,steel);break;
            case "shaft":Plate(19,2,rust);for(int x=-14;x<16;x+=8)Rect(x,-2,3,4,rust);break;
            case "wall":Plate(3,8,steel);break;
            case "panel":Plate(15,8,colors[Pick.Paint.Color]);break;
            case "block":
                Plate(18,10,steel);
                int count=Pick.K==Kind.Мотор?Pick.Cylinders:4;
                for(int i=0;i<count;i++)Rect(-4*(count-1)+8*i-3,-8,6,15,Ink);
                break;
            case "rod":Plate(2,6,steel);Rect(-1,3,2,2,rust);break;
            case "piston":Plate(3,3,steel);Rect(-2,-1,4,1,Ink);break;
            case "spring":for(int y=-5;y<=5;y+=2)Rect(-3,y,6,1,rust);break;
            case "joint":Plate(2,3,steel);Rect(-1,-1,2,2,Gold);break;
            case "link":Plate(3,2,steel);Rect(-1,-2,2,4,steel);break;
            case "crew":Rect(-2,-2,4,5,rust);Rect(-2,-5,4,3,Color.Wheat);Rect(-2,-6,4,2,steel);break;
            default:Plate(5,3,steel);Rect(-3,-1,6,2,dark);break;
        }
    }
    void Bench(){
        int n=Done;
        Text(Pick.Name+" / "+n+" ИЗ "+kit.Length,396,87,Gold,19);
        Text("ДЕТАЛИ",945,87,Color.White,18);
        Box(20,126,750,450,new Color(22,39,50));
        for(int x=40;x<770;x+=15)for(int y=133;y<575;y+=15)Box(x,y,2,2,new Color(51,78,90));
        for(int i=0;i<n;i++)PieceArt(kit[i],Socket(kit[i]),15);
        if(n<kit.Length){
            var target=Socket(kit[n]);
            PieceArt(kit[n],target,15,true);
            int x=(int)target.X,y=(int)target.Y;
            Box(x-21,y-3,42,6,Ink);Box(x-3,y-21,6,42,Ink);
            Box(x-16,y-1,32,3,Color.White);Box(x-1,y-16,3,32,Color.White);
            for(int j=0;j<Math.Min(3,kit.Length-n);j++){
                int k=Tray(j),top=142+j*140;
                Box(790,top,308,132,k==held?Mint:Panel);Box(794,top+4,300,124,Panel);
                PieceArt(kit[k],new(944,top+49),4);
                Text(kit[k].Name,944,top+108,k==held?Mint:Color.White,14);
            }
            Text("НА МЕСТО С КРЕСТОМ / "+kit[n].Name,395,605,Mint,15);
            if(carrying)PieceArt(kit[held],hand,9);
        }else{
            Text("УЗЕЛ ГОТОВ",944,225,Mint,19);
            Text(Balance.Cost(Pick).ToString(),944,275,Gold,17);
            Btn(790,330,310,"ЗАКРЕПИТЬ",()=>{
                if(!Shop.Fasten(world,Pick)){note="МАЛО РЕСУРСОВ";return;}
                fitted=selected;assembly=.55f;screen=4;NextPart();world.Save();
            },true,85);
        }
        Text(note,910,610,Color.Salmon,12);
        Text(n<kit.Length ? kit[held>=0?held:n].Description : PartLore.Describe(Pick),
            560,636,Color.White,13);
        Btn(20,656,345,"< К МАШИНЕ",()=>{screen=4;note="";});
        if(n>0)Btn(380,656,350,"СНЯТЬ ПОСЛЕДНЮЮ",()=>{Doc.Work[selected]=n-1;held=-1;note="";world.Save();});
        Btn(745,656,355,"К ФАБРИКЕ",()=>{garage=false;screen=0;});
    }
}


