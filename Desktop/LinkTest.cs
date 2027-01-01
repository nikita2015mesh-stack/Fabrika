public partial class FactoryGame
{
    public void LinkTest(bool host){
        address="127.0.0.1";choice[0]=host?2:1;
        StartNet(host);
        if(link==null)throw new Exception("socket");
        int elapsedFrames=0;
        for(int i=0;i<500&&elapsedFrames<200;i++){
            cmd[local]=new(){Fire=true,Aim=local*MathF.PI,Gas=.35f};
            NetTick(.016f);
            if(connected)elapsedFrames++;
            Thread.Sleep(16);
        }
        Console.WriteLine($"{local} {connected} {drivers[0].Life} {drivers[1].Life} {drivers[1].P.X}");
        Console.WriteLine(string.Join(",",drivers.Select(d=>d.Wreck.Cells.Values.Sum(v=>v.Count))));
        foreach(var d in drivers){
            using var stream=new MemoryStream();
            using var writer=new BinaryWriter(stream);
            foreach(var pair in d.Wreck.Cells.OrderBy(p=>p.Key))foreach(var cell in pair.Value){
                writer.Write(pair.Key);writer.Write(cell.P.X);writer.Write(cell.P.Y);writer.Write(cell.P.Z);
                writer.Write(cell.Color.PackedValue);
            }
            Console.WriteLine(Convert.ToHexString(System.Security.Cryptography.SHA256.HashData(stream.ToArray())));
        }
        if(drivers.Any(d=>d.Wreck.Count<1)||!connected||drivers[0].Life>=drivers[0].Max||drivers[1].Life>=drivers[1].Max||
            drivers[1].P.X>=38||drivers[0].Extra!=1)throw new Exception("sync");
        Thread.Sleep(400);
        LeaveCity();
    }
}



