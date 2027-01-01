using Microsoft.Xna.Framework;

public partial class FactoryGame
{
    // Shared edges keep the five projections aligned. Dimensions are half-spans.
    internal record Hull(int L=52,int W=27,int H=18,int Nose=12,int Tail=2,int Front=2,int Rear=0,int Lip=0){
        public Vector2[] Outline(int step){
            float a=L,b=L,c=W,d=W;
            switch(step){
                case 1:return [new(-L+Tail,-H/2f),new(L-Nose,-H/2f),new(L,H/2f),new(-L,H/2f)];
                case 2:case 3:
                    float top=W-(step==2?Front:Rear);
                    return [new(-top,-H/2f),new(top,-H/2f),new(W,H/2f),new(-W,H/2f)];
                case 4:a-=Tail;b-=Nose;c+=Lip-Rear;d+=Lip-Front;break;
            }
            return [new(-a,-c),new(b,-d),new(b,d),new(-a,c)];
        }
        public Hull MoveCorner(int step,int corner,Vector2 point){
            int x=(int)MathF.Round(Math.Abs(point.X)),y=(int)MathF.Round(Math.Abs(point.Y));
            bool left=corner is 0 or 3;
            switch(step){
                case 0:return this with{L=Math.Clamp(x,36,60),W=Math.Clamp(y,20,30)};
                case 1:
                    int inset=Math.Clamp((int)MathF.Round(L+(left?point.X:-point.X)),0,20);
                    return this with{H=Math.Clamp(2*y,12,30),Tail=left?inset:Tail,Nose=left?Nose:inset};
                case 2:return this with{Front=Math.Clamp(W-x,0,8)};
                case 3:return this with{Rear=Math.Clamp(W-x,0,8)};
                default:return this with{Lip=Math.Clamp(y-W+(left?Rear:Front),0,5)};
            }
        }
        public Plan Build(int step){
            var d=new Plan();
            var floor=d.Add(Kind.Днище,0,0,6,2*L,2*W,2);
            floor.Points=new(Outline(0));
            if(step==0)return d;
            Part side=null;
            foreach(int sign in new[]{-1,1}){
                side=d.Add(Kind.Борт,0,sign*(W-1),8,2*L,2,H,floor.Id,1);
                side.Profile=new(Outline(1));
                side.FrontInset=Front;side.RearInset=Rear;
            }
            if(step>=2){
                var front=d.Add(Kind.Лоб,L-1,0,8,2,2*W,H,floor.Id,2);
                front.FrontInset=Nose;front.TopInset=Front;
            }
            if(step>=3){
                var rear=d.Add(Kind.Корма,1-L,0,8,2,2*W,H,floor.Id,2);
                rear.RearInset=Tail;rear.TopInset=Rear;
            }
            if(step==4){
                var roof=d.Add(Kind.Крыша,(Tail-Nose)/2,0,8+H,2*L-Nose-Tail,2*(W+Lip-Math.Min(Front,Rear)),2,side.Id,3);
                roof.Points=Outline(4).Select(v=>v-roof.Pos).ToList();
                roof.Mounts.AddRange(d.Parts.Where(p=>p.K is Kind.Борт or Kind.Лоб or Kind.Корма && p!=side).Select(p=>p.Id));
            }
            return d;
        }
    }

    static readonly string[] hullTitles=["ДНИЩЕ / ВИД СНИЗУ","БОРТА / ВИД СЛЕВА","ЛОБ / ВИД СПЕРЕДИ","КОРМА / ВИД СЗАДИ","КРЫША / ВИД СВЕРХУ"];
    static readonly string[] hullTips=["ПОТЯНИ УГОЛ / МЕНЯЙ ДЛИНУ И ШИРИНУ","ДВИГАЙ ВЕРХНИЙ УГОЛ / ВТОРОЙ БОРТ ПОВТОРИТ ФОРМУ","СДВИНЬ ВЕРХНИЕ УГЛЫ К ЦЕНТРУ / ЛОБ СУЗИТСЯ","ПОТЯНИ ВЕРХНИЙ УГОЛ / БОРТА ПОДСТРОЯТСЯ","ПОТЯНИ КРАЙ НАРУЖУ / ДОБАВЬ СВЕС КРЫШИ"];
    Hull hull,shownHull;
    Plan hullPreview;
    int hullStep,hullCorner=-1,shownStep=-1;
    readonly System.Diagnostics.Stopwatch lesson=new();
    static readonly Vector2 hullCenter=new(335,352);
    float HullScale=>hullStep is 2 or 3?9:5;
    void BeginHull(){
        screen=18;hull=new();HullStep(0);
    }
    void HullStep(int n){
        lesson.Reset();hullCorner=-1;hullStep=n;
        yaw=n==3?3.9f:.78f;elevation=.55f;
    }
    void FinishHull(bool blank){
        var plan=blank?new Plan():hull.Build(4);
        plan.Name="ПРОЕКТ "+(Shop.Plans.Count+1);
        Shop.Add(plan);OpenPlan(Shop.Index);panel=false;
        if(!blank)SelectPart(plan.Parts.Last().Id);
    }
    void HullPress(Vector2 pos){
        if(lesson.IsRunning)return;
        if(pos.X>=660&&pos.Y>=135&&pos.Y<565){
            orbit=true;start=pos;turnStart=new(yaw,elevation);return;
        }
        var path=hull.Outline(hullStep);
        for(int i=0;i<4;i++){
            if(hullStep is 1 or 2 or 3&&i>=2)continue;
            if(Vector2.Distance(pos,hullCenter+path[i]*HullScale)>35)continue;
            hullCorner=i;start=pos;origin=path[i];return;
        }
    }
    void HullDrag(Vector2 pos)=>hull=hull.MoveCorner(hullStep,hullCorner,origin+(pos-start)/HullScale);

    void HullScreen(){
        int n=hullStep;
        bool demo=lesson.IsRunning;
        Hull visible=hull;
        if(demo){
            // Animate the same drag used by the player on a disposable example.
            float t=(float)(lesson.Elapsed.TotalSeconds%4);
            float progress=MathHelper.SmoothStep(0,1,Math.Clamp((t-.6f)/1.7f,0,1));
            var example=new Hull();
            var target=n switch{0=>new Vector2(38,-21),1=>new Vector2(32,-14),2 or 3=>new Vector2(19,-9),_=>new Vector2(40,-30)};
            visible=example.MoveCorner(n,1,Vector2.Lerp(example.Outline(n)[1],target,progress));
        }
        if(shownHull!=visible||shownStep!=n){
            shownHull=visible;shownStep=n;hullPreview=visible.Build(n);
            foreach(var p in hullPreview.Parts)p.Paint=new(p.K==hullPreview.Parts.Last().K?3:2);
        }
        Text($"{n+1}/5  "+hullTitles[n],532,87,Gold,19);
        if(n==0&&!demo)Btn(20,59,208,"БЕЗ МАСТЕРА",()=>FinishHull(true));
        Btn(920,59,180,demo?"ЗАКРЫТЬ":"? ПОМОЩЬ",()=>{if(demo)lesson.Reset();else lesson.Restart();},demo);
        clip=new(20,135,630,435);
        Box(20,135,630,435,Panel);Box(665,135,435,435,new Color(24,38,48));
        for(int x=35;x<650;x+=20)for(int y=152;y<560;y+=20)Box(x,y,2,2,new Color(81,107,117));
        Text(demo?"ПОКАЗ / ПРИМЕР":"КОНТУР",335,171,demo?Gold:Mint,15);
        var path=visible.Outline(n).Select(v=>hullCenter+v*HullScale).ToArray();
        for(int i=0;i<4;i++)Line(path[i],path[(i+1)%4],Gold,4);
        for(int i=0;i<4;i++){
            if(n is 1 or 2 or 3&&i>=2)continue;
            int x=(int)path[i].X,y=(int)path[i].Y;
            if(demo&&i==1)Box(x-22,y-22,44,44,Mint);
            Box(x-13,y-13,26,26,i==hullCorner||i==1?Mint:Color.White);
            Box(x-8,y-8,16,16,Ink);
        }
        Text("СБОРКА",883,171,Color.White,16);
        model.Show(this,hullPreview,new(665,231,435,245),yaw,elevation,1.53f);
        Text("ВЕДИ ДЛЯ ПОВОРОТА",883,535,Mint,13);
        Text(hullTips[n],560,615,Mint,15);
        if(demo){
            Btn(20,662,540,"ПОВТОРИТЬ",()=>lesson.Restart());
            Btn(565,662,535,"ПОПРОБОВАТЬ",()=>lesson.Reset(),true);return;
        }
        Btn(20,662,225,n==0?"В ЦЕХ":"НАЗАД",()=>{if(n==0)screen=0;else HullStep(n-1);});
        Btn(250,662,266,"ВАРИАНТ",()=>hull=n switch{
            0=>hull.L>46?hull with{L=42,W=24}:hull with{L=56,W=28},
            1=>hull.Nose>0?hull with{Nose=0,Tail=0,H=24}:hull with{Nose=18,Tail=6,H=16},
            2=>hull with{Front=hull.Front>4?0:7},
            3=>hull with{Rear=hull.Rear>4?0:7},
            _=>hull with{Lip=hull.Lip>0?0:4}});
        Btn(520,662,260,"СБРОС ШАГА",()=>hull=n switch{
            0=>hull with{L=52,W=27},1=>hull with{H=18,Nose=12,Tail=2},
            2=>hull with{Front=2},3=>hull with{Rear=0},_=>hull with{Lip=0}});
        Btn(785,662,315,n==4?"ГОТОВО":"ДАЛЕЕ",()=>{if(n==4)FinishHull(false);else HullStep(n+1);},true);
    }
}
