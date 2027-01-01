using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Input;
using Microsoft.Xna.Framework.Input.Touch;

public partial class FactoryGame
{
    const int CitySize=52;
    static bool Wall(Vector2 p){
        if(p.X<1||p.Y<1||p.X>=51||p.Y>=51)return true;
        return p.X%12>=5&&p.X%12<12&&p.Y%12>=5&&p.Y%12<12;
    }
    static Vector2 Heading(float a)=>new(MathF.Cos(a),MathF.Sin(a));
    static float Bearing(Vector2 v)=>MathF.Atan2(v.Y,v.X);
    static float Diff(float a)=>MathHelper.WrapAngle(a);
    static bool ClearPath(Vector2 a,Vector2 b){
        int steps=(int)(Vector2.Distance(a,b)*12)+1;
        for(int i=1;i<steps;i++)if(Wall(Vector2.Lerp(a,b,(float)i/steps)))return false;
        return true;
    }
    public struct CommandState {public float Gas,Steer,Aim;public bool Fire;public int Ammo;}
    public class Driver {
        internal DamageModel Wreck;
        public Vector2 P;
        public float Hull,Aim,Aux,Speed,Reload,Small,Flash,Hurt;
        public int Life,Max,Damage,Extra;
        public bool MachineGun,Rockets;
        public float Burst,Salvo;
        public float Limit;
        public float MissileTime,Course,Notice;
        public Vector2 Missile;
        public int LastDamage,TrackHits;
        public Driver(Plan d,int side){
            Wreck=new(d);
            P=new(side==0?14:38,26.5f);
            Hull=Aim=Aux=side*MathF.PI;
            Life=Max=90+Math.Min(60,d.Parts.Where(p=>p.K is Kind.Днище or Kind.Борт or Kind.Лоб).Sum(p=>p.Armor)*6);
            var guns=d.Parts.Where(p=>p.Gun).OrderByDescending(p=>p.X).ToArray();
            Damage=Math.Clamp(17+guns[0].Bore/8,20,42);
            Extra=Math.Clamp(Math.Min(d.Parts.Count(p=>p.K==Kind.Башня),guns.Length)-1,0,3);
            Limit=Math.Clamp(Balance.Speed(d)*.55f,2.4f,5.6f);
            MachineGun=d.Parts.Any(p=>p.K==Kind.Пулемет);
            Rockets=d.Parts.Any(p=>p.K==Kind.Ракетница);
            Reload=side*.8f;Small=1;
        }
    }
    Driver[] drivers;
    readonly CommandState[] cmd=new CommandState[2];
    int local,selectedAmmo;
    static readonly string[] ammoNames=["БРОНЕБОЙНЫЙ","ПОДКАЛИБЕРНЫЙ","ОФ","ПТУР","НУРС","РАКЕТА","ПУЛЕМЕТ","КУМУЛЯТИВНЫЙ"];
    float look,elapsed;
    Vector2 pad;
    int padId=-1,lookId=-1;
    float fingerX;
    bool realBot;
    float trigger;
    static bool Free(Vector2 p){
        foreach(int x in new[]{-1,1})foreach(int y in new[]{-1,1})
            if(Wall(p+new Vector2(x,y)*.69f))return false;
        return true;
    }
    void EnterCity(bool ai,int seat=0){
        selectedAmmo=0;inspectEnemy=false;inspectAngle=.85f;
        screen=15;routeTime=trigger=0;local=seat;realBot=ai;elapsed=0;
        drivers=[new(tanks[0],0),new(tanks[1],1)];
        Array.Clear(cmd);look=drivers[local].Aim;pad=Vector2.Zero;padId=lookId=-1;
    }
    void CityControls(){
        var inv=Matrix.Invert(Layout());
        float gas=0,steer=0;bool fire=false;
        void Finger(int id,Vector2 p,bool first,bool up){
            if(drivers[0].Life<=0||drivers[1].Life<=0){
                if(first&&p.Y>=645){if(p.X<370)LeaveCity();else inspectEnemy=!inspectEnemy;return;}
                if(first){lookId=id;fingerX=p.X;}
                if(id==lookId&&!up){inspectAngle+=(p.X-fingerX)*.012f;fingerX=p.X;}
                return;
            }
            if(first){
                if(p.X>=815&&p.Y>=362&&p.Y<460){selectedAmmo=(selectedAmmo+(p.X<967?7:1))%8;return;}
                if(p.X<172&&p.Y<76){LeaveCity();return;}
                if(p.X<365&&p.Y>365)padId=id;
                else if(p.X<885||p.Y<460){lookId=id;fingerX=p.X;}
            }
            if(id==padId){
                if(up){padId=-1;pad=Vector2.Zero;return;}
                pad=(p-new Vector2(181,557))/108;
                if(pad.Length()>1)pad.Normalize();
                gas=-pad.Y;steer=pad.X;
            }else if(id==lookId){
                if(up){lookId=-1;return;}
                look=Diff(look+(p.X-fingerX)*.006f);fingerX=p.X;
            }else if(!up&&p.X>=885&&p.Y>=460)fire=true;
        }
#if ANDROID
        var touches=TouchPanel.GetState();
        foreach(var t in touches)Finger(t.Id,Vector2.Transform(t.Position,inv),t.State==TouchLocationState.Pressed,t.State==TouchLocationState.Released);
#else
        var m=Mouse.GetState();bool pressed=m.LeftButton==ButtonState.Pressed;
        if(pressed||down)Finger(0,Vector2.Transform(m.Position.ToVector2(),inv),pressed&&!down,!pressed);
        down=pressed;
        var k=Keyboard.GetState();
        if(k.IsKeyDown(Keys.W))gas=1;if(k.IsKeyDown(Keys.S))gas=-1;
        if(k.IsKeyDown(Keys.A))steer=-1;if(k.IsKeyDown(Keys.D))steer=1;
        fire|=k.IsKeyDown(Keys.Space);
        if(k.IsKeyDown(Keys.Escape))LeaveCity();
#endif
        trigger=fire?.12f:Math.Max(0,trigger-.0167f);
        cmd[local]=new(){Gas=gas,Steer=steer,Aim=look,Ammo=selectedAmmo,Fire=trigger>0};
    }
    // Search street cells only when cover hides the opponent.
    Vector2 Waypoint(Vector2 start,Vector2 goal){
        var queue=new Queue<(Vector2 point,Vector2 first)>();
        var seen=new HashSet<Vector2>();
        var origin=new Vector2(MathF.Floor(start.X)+.5f,MathF.Floor(start.Y)+.5f);
        queue.Enqueue((origin,origin));seen.Add(origin);
        while(queue.TryDequeue(out var node)){
            if(Vector2.Distance(node.point,goal)<1.6f)return node.first;
            foreach(var dir in new[]{Vector2.UnitX,-Vector2.UnitX,Vector2.UnitY,-Vector2.UnitY}){
                var next=node.point+dir;
                if(seen.Add(next)&&Free(next))queue.Enqueue((next,node.point==origin?next:node.first));
            }
        }
        return goal;
    }
    float routeTime;
    Vector2 waypoint;
    void Simulate(float dt){
        if(drivers.Any(d=>d.Life<=0))return;
        elapsed+=dt;
        for(int i=0;i<2;i++){
            var d=drivers[i];var target=drivers[1-i];
            Vector2 delta=target.P-d.P;
            float bearing=Bearing(delta);
            bool visible=ClearPath(d.P,target.P);
            var input=cmd[i];
            if(realBot&&i==1){
                if(!visible&&elapsed>=routeTime){waypoint=Waypoint(d.P,target.P);routeTime=elapsed+.22f;}
                float error=Diff((visible?bearing:Bearing(waypoint-d.P))-d.Hull);
                input=new(){Gas=visible&&delta.Length()<8?-.45f:Math.Abs(error)<.7f?.65f:0,
                    Steer=Math.Clamp(error*2,-1,1),Aim=bearing+.055f*MathF.Sin(elapsed*2),Fire=visible&&elapsed>2};
            }
            float drift=d.Wreck.Tracks switch{1=>-.85f,2=>.85f,_=>0};
            d.Hull=Diff(d.Hull+(input.Steer*1.72f+drift*input.Gas)*dt*(d.Wreck.Tracks==3?0:1));
            if(d.Wreck.Tracks==3)d.Speed=0;
            d.Speed=MathHelper.Lerp(d.Speed,input.Gas*d.Wreck.Mobility*d.Limit*(input.Gas<0?.65f:1),Math.Min(1,dt*4));
            var step=Heading(d.Hull)*d.Speed*dt;
            foreach(var v in new[]{new Vector2(step.X,0),new Vector2(0,step.Y)})
                if(Free(d.P+v)&&Vector2.Distance(target.P,d.P+v)>2.1f)d.P+=v;
            d.Aim=Diff(d.Aim+Math.Clamp(Diff(input.Aim-d.Aim),-dt*2.7f,dt*2.7f));
            d.Aux=Diff(d.Aux+Math.Clamp(Diff(bearing-d.Aux),-dt*1.45f,dt*1.45f));
            d.Reload-=dt;d.Small-=dt;d.Flash-=dt;d.Hurt-=dt;
            void Hit(int amount){
                if(target.Life<=0)return;
                int actual=Math.Min(target.Life,amount);
                target.LastDamage=(target.Notice>.85f?target.LastDamage:0)+actual;
                target.Notice=1.15f;
                target.Life-=actual;
                if(actual>0)target.Hurt=.18f;
            }
            void Impact(int type,float angle,float offset){
                float relative=Diff(angle-target.Hull);
                if(type==6){
                    if(++target.TrackHits>=6){
                        target.TrackHits=0;
                        target.Wreck.Tracks|=offset<0?1:2;
                    }
                    Hit(1);return;
                }
                int amount=ResolveDamage(tanks[1-i],type,d.Damage,delta.Length(),relative);
                if(amount>0)target.Wreck.Strike(relative,offset);
                Hit(amount);
            }
            if(d.MissileTime>0){
                d.MissileTime-=dt;
                d.Course=Diff(d.Course+Math.Clamp(Diff(input.Aim-d.Course),-2*dt,2*dt));
                var next=d.Missile+Heading(d.Course)*dt*13;
                if(Wall(next)||!ClearPath(d.Missile,next))d.MissileTime=0;
                else if(Vector2.Distance(next,target.P)<1){
                    Impact(3,d.Course,0);d.MissileTime=0;
                }
                d.Missile=next;
            }
            int ammo=input.Ammo;
            if(input.Fire&&d.Reload<=0&&d.MissileTime<=0){
                d.Reload=realBot&&i==1?3.4f:ammo switch{3=>5,4=>2.8f,5=>3,6=>.15f,_=>2.1f};
                d.Flash=ammo==6?.05f:.15f;
                if(ammo==3){d.Missile=d.P;d.Course=d.Aim;d.MissileTime=5;}
                else
                if(visible&&Math.Abs(Diff(bearing-d.Aim))<MathF.Atan2(.94f,delta.Length())){
                    float offset=MathF.Sin(Diff(d.Aim-bearing))*delta.Length()*44;
                    Impact(ammo,d.Aim,offset);
                    
                }
            }
            d.Burst-=dt;d.Salvo-=dt;
            if(input.Fire&&visible&&Math.Abs(Diff(bearing-d.Aim))<MathF.Atan2(.94f,delta.Length())){
                if(ammo!=6&&d.MachineGun&&d.Burst<=0){Impact(6,d.Aim,Diff(d.Aim-bearing));d.Burst=.25f;}
                if(d.Rockets&&d.Salvo<=0){Hit(12);d.Salvo=6;}
            }
            if(d.Extra>0&&visible&&d.Small<=0&&Math.Abs(Diff(bearing-d.Aux))<.035f){
                d.Small=2.6f;Hit(2*d.Extra);
            }
            if(target.Life<=0)break;
        }
    }
    static int ResolveDamage(Plan plan,int type,int power,float distance,float angle){
        var plate=MathF.Cos(angle)<-.65f?Kind.Лоб:Kind.Борт;
        float armor=4+plan.Parts.Where(p=>p.K==plate).Select(p=>p.Armor).DefaultIfEmpty(1).Max();
        if(plate==Kind.Лоб)armor+=2;
        float penetration=type switch{1=>17,2=>5,3=>22,4=>4+distance*.38f,5=>10,6=>0,7=>19,_=>9};
        if(type==6)return 1;
        if(penetration<armor)return type==2?power/2:0;
        return (int)(power*(type switch{1=>.8f,2=>1.5f,3=>2.2f,4=>1.3f,5=>1.4f,7=>.75f,_=>1}));
    }
    void CityTick(float dt){
        #if !ANDROID
        if(smoke)return;
        #endif
        foreach(var d in drivers)d.Notice=Math.Max(0,d.Notice-dt);
        foreach(var d in drivers)d.Wreck.Effect=Math.Max(0,d.Wreck.Effect-dt);
        CityControls();if(screen!=15)return;
        if(realBot)Simulate(Math.Min(dt,.06f));else NetTick(dt);
    }
    void LeaveCity(){link?.Dispose();link=null;screen=12;pad=Vector2.Zero;}
}





