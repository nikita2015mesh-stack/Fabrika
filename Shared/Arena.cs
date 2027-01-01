using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    readonly int[] choice={0,1}, hp=new int[2], posX=new int[2], power=new int[2];
    readonly Plan[] tanks=new Plan[2];
    int turn,wind,travel,impact;
    bool bot,moved;
    float flight,delay;
    string result="";
    string Pilot(int i)=>i==0?"ИГРОК 1":bot?"БОТ":"ИГРОК 2";
    int DistanceToTarget=>posX[1]-posX[0];
    int Range(int strength)=>strength*10+wind*(1-2*turn);
    int Damage(int i)=>Math.Clamp(17+tanks[i].Parts.Where(p=>p.Gun).Max(p=>p.Bore)/8,20,42);
    int Health(int i)=>90+Math.Min(60,tanks[i].Parts.Where(p=>p.K is Kind.Днище or Kind.Борт or Kind.Лоб).Sum(p=>p.Armor)*6);
    void StartFight(bool ai){
        screen=13;turn=0;bot=ai;flight=delay=0;result="";moved=false;
        wind=Random.Shared.Next(-8,9)*10;
        for(int i=0;i<2;i++){hp[i]=Health(i);posX[i]=150+820*i;power[i]=65;}
    }
    void Shoot(){
        travel=Range(power[turn]);flight=1;result="";
    }
    void FightTick(float dt){
        if(hp.Min()<=0)return;
        if(flight>0){
            flight=Math.Max(0,flight-dt);
            if(flight>0)return;
            impact=posX[turn]+(1-2*turn)*travel;
            int miss=Math.Abs(travel-DistanceToTarget);
            int hit=miss<45?Damage(turn):miss<90?Damage(turn)/2:0;
            hp[1-turn]=Math.Max(0,hp[1-turn]-hit);
            result=hit==0?"ПРОМАХ":"УРОН "+hit;
            delay=1;return;
        }
        if(delay>0){
            delay=Math.Max(0,delay-dt);
            if(delay>0)return;
            turn=1-turn;moved=false;wind=Random.Shared.Next(-8,9)*10;
        }
        if(bot&&turn==1){
            posX[1]=Math.Clamp(posX[1]+Random.Shared.Next(-1,2)*50,720,990);
            power[1]=(DistanceToTarget+wind)/10+Random.Shared.Next(-7,8);
            Shoot();
        }
    }
    void Arena(){
        if(screen==12){
            var options=Shop.Plans.Where(d=>d.Parts.Any(p=>p.Gun)&&d.Parts.Any(p=>p.K==Kind.Днище)).Concat(samples).ToArray();
            Text("ДУЭЛЬ  /  ВЫБОР МАШИН",560,110,Gold,24);
            for(int i=0;i<2;i++){
                int k=i,x=30+i*540;
                choice[i]%=options.Length;
                tanks[i]=options[choice[i]];
                (i==0?model:rival).Show(this,tanks[i],new(x,155,520,260),i==0?.45f:MathF.PI-.45f,.38f,1.42f,enemy:i==1);
                Btn(x,420,520,tanks[i].Name+"  >",()=>choice[k]++);
                int extra=Math.Clamp(Math.Min(tanks[i].Parts.Count(p=>p.K==Kind.Башня),tanks[i].Parts.Count(p=>p.Gun))-1,0,3);
                Text($"БРОНЯ {Health(i)}   УРОН {Damage(i)}"+(extra>0?" + "+2*extra:""),x+260,505,i==0?Mint:Color.Salmon,15);
            }
            Btn(30,560,350,"БОЙ С БОТОМ",()=>EnterCity(true),true,80);Btn(385,560,350,"ПО СЕТИ",OpenLobby,false,80);
            Btn(740,560,350,"ПО ХОДАМ / 2 ИГРОКА",()=>StartFight(false),false,80);
            Btn(30,660,300,"< ЦЕХ",()=>screen=0);return;
        }
        Box(20,145,1080,330,new Color(48,77,99));
        Box(805,193,78,78,new Color(255,204,120));
        for(int i=0;i<108;i++){
            int h=(int)(87+37*Math.Sin(i*.21)+19*Math.Sin(i*.47));
            Box(20+i*10,450-h,10,h,new Color(66,98,114));
            h=(int)(40+27*Math.Cos(i*.14)+8*Math.Cos(i*.64));
            Box(20+i*10,450-h,10,h,new Color(33,58,75));
        }
        Box(20,450,1080,44,new Color(109,79,63));Box(20,450,1080,7,new Color(222,159,86));
        for(int i=0;i<2;i++){
            Color tint=i==0?Mint:Color.Salmon;
            Text(Pilot(i)+" / "+hp[i],200+720*i,85,tint,18);
            Box(30+i*720,110,340,14,Panel);Box(30+i*720,110,340*hp[i]/Health(i),14,tint);
            (i==0?model:rival).Show(this,tanks[i],new(posX[i]-125,351,250,141),i==0?.15f:MathF.PI-.15f,.23f,1.52f,enemy:i==1);
        }
        Text("ВЕТЕР "+(wind>=0?"> ":"< ")+Math.Abs(wind),560,97,Gold,16);
        if(flight>0){
            float t=1-flight;
            Box(posX[turn]+(int)((1-2*turn)*travel*t)-6,404-(int)(870*t*(1-t)),14,14,Gold);
        }else if(delay>0){
            for(int i=0;i<18;i++)Box(impact+(int)(Math.Sin(i*7)*45*delay),440-(int)(i*5*delay),12,12,i%2==0?Gold:Color.OrangeRed);
            Text(result,560,266,Gold,25);
        }
        Btn(20,668,200,"< АРЕНА",()=>screen=12);
        if(hp.Min()==0){
            Text("ПОБЕДА / "+Pilot(turn),560,540,Gold,24);
            Btn(350,610,420,"РЕВАНШ",()=>StartFight(bot),true,76);return;
        }
        Text($"ХОД / {Pilot(turn)}    ЦЕЛЬ {DistanceToTarget}    ДАЛЬНОСТЬ {Range(power[turn])}",560,535,Color.White,16);
        if(flight+delay>0||bot&&turn==1)return;
        Btn(20,580,150,"- 5",()=>power[turn]=Math.Max(15,power[turn]-5),false,70);
        Btn(175,580,150,"+ 5",()=>power[turn]=Math.Min(100,power[turn]+5),false,70);
        if(!moved)foreach(int dir in new[]{-1,1})Btn(dir<0?340:555,580,210,dir<0?"< ЕХАТЬ":"ЕХАТЬ >",()=>{
            int x=Math.Clamp(posX[turn]+dir*Math.Clamp((int)(Balance.Speed(tanks[turn])*10),30,100),130+590*turn,400+590*turn);
            moved=x!=posX[turn];posX[turn]=x;
        },false,70);
        Btn(790,580,310,"ОГОНЬ",Shoot,true,70);
        Text("МЕНЯЙ СИЛУ ВЫСТРЕЛА КНОПКАМИ - И +",650,695,Mint,13);
    }
}



